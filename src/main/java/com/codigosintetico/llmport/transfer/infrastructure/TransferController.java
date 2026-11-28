package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.transfer.application.RequestTransfer;
import com.codigosintetico.llmport.transfer.application.TransferService;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.math.BigDecimal;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TransferController {

    private final RequestTransfer requestTransfer;
    private final TransferService transfers;

    TransferController(RequestTransfer requestTransfer, TransferService transfers) {
        this.requestTransfer = requestTransfer;
        this.transfers = transfers;
    }

    @PostMapping("/transfers")
    @Operation(summary = "Request a transfer",
            description = "Role customer. The source account must belong to the caller. Stores the transfer as "
                    + "RECEIVED and answers at once; it moves no money. Repeating the Idempotency-Key of the same "
                    + "customer returns the transfer of the first request.")
    @ApiResponse(responseCode = "202", description = "Transfer received; screening happens asynchronously")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    @ApiResponse(responseCode = "422", ref = "#/components/responses/Unprocessable")
    ResponseEntity<TransferResponse> request(
            @Parameter(description = "Any unique string per intended transfer") @RequestHeader("Idempotency-Key")
            String idempotencyKey, @RequestBody TransferRequest body, @Parameter(hidden = true) Caller caller) {
        Transfer received = requestTransfer.handle(caller, idempotencyKey, body.toOrder());
        URI location = URI.create("/transfers/" + received.id());
        return ResponseEntity.accepted().location(location).body(TransferResponse.of(received));
    }

    @GetMapping("/transfers/{id}")
    @Operation(summary = "Get a transfer",
            description = "Roles customer (own transfers only) or compliance_analyst. Status is RECEIVED, "
                    + "SCREENING, APPROVED, HELD, REJECTED or SETTLED")
    @ApiResponse(responseCode = "200", description = "The transfer and its current status")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    TransferResponse find(@PathVariable("id") String id, @Parameter(hidden = true) Caller caller) {
        return TransferResponse.of(transfers.findFor(caller, id));
    }

    @PostMapping("/transfers/{id}/release")
    @Operation(summary = "Release a held transfer",
            description = "Role compliance_analyst. The reviewer recorded is the authenticated analyst")
    @ApiResponse(responseCode = "200", description = "The transfer, now APPROVED")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    TransferResponse release(@PathVariable("id") String id, @Parameter(hidden = true) Caller caller) {
        return TransferResponse.of(transfers.releaseAfterHumanReview(id, caller.id()));
    }

    @PostMapping("/transfers/{id}/reject")
    @Operation(summary = "Reject a held transfer",
            description = "Role compliance_analyst. The reviewer recorded is the authenticated analyst")
    @ApiResponse(responseCode = "200", description = "The transfer, now REJECTED")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    TransferResponse reject(@PathVariable("id") String id, @Parameter(hidden = true) Caller caller) {
        return TransferResponse.of(transfers.rejectAfterHumanReview(id, caller.id()));
    }

    record TransferRequest(String sourceAccountId, String targetAccountId, BigDecimal amount, String currency) {

        TransferOrder toOrder() {
            return new TransferOrder(sourceAccountId, targetAccountId, new Money(amount, currency));
        }
    }

    record TransferResponse(String id, TransferOrder order, TransferStatus status, String reason) {

        static TransferResponse of(Transfer transfer) {
            return new TransferResponse(transfer.id(), transfer.order(), transfer.status(), transfer.reason());
        }
    }
}

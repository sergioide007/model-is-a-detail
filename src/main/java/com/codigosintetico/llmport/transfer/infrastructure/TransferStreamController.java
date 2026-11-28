package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.infrastructure.TransferController.TransferResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
class TransferStreamController {

    private final TransferTimeline timeline;

    TransferStreamController(TransferTimeline timeline) {
        this.timeline = timeline;
    }

    @GetMapping(path = "/transfers/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Follow a transfer live",
            description = "Roles customer (own transfers only) or compliance_analyst. Server-Sent Events: one "
                    + "'status' event per status change, starting with the current one. The stream ends at REJECTED "
                    + "or SETTLED, or after transfer.follow.max-duration")
    @ApiResponse(responseCode = "200", description = "A stream of the transfer at each status change",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                    schema = @Schema(implementation = TransferResponse.class)))
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    Flux<ServerSentEvent<TransferResponse>> events(@PathVariable("id") String id, @Parameter(hidden = true) Caller caller) {
        return timeline.follow(caller, id).map(TransferStreamController::event);
    }

    @GetMapping("/transfers/{id}/decision")
    @Operation(summary = "Wait for the screening decision",
            description = "Roles customer (own transfers only) or compliance_analyst. Answers as soon as the "
                    + "transfer leaves RECEIVED and SCREENING, or with its current status when the wait expires")
    @ApiResponse(responseCode = "200", description = "The transfer, decided or as it is when the wait expired")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    Mono<TransferResponse> decision(@PathVariable("id") String id,
            @Parameter(description = "Longest wait, capped by transfer.follow.max-wait")
            @RequestParam(name = "waitSeconds", defaultValue = "10") long waitSeconds,
            @Parameter(hidden = true) Caller caller) {
        return timeline.decision(caller, id, Duration.ofSeconds(Math.max(0, waitSeconds))).map(TransferResponse::of);
    }

    private static ServerSentEvent<TransferResponse> event(Transfer transfer) {
        return ServerSentEvent.builder(TransferResponse.of(transfer)).event("status").build();
    }
}

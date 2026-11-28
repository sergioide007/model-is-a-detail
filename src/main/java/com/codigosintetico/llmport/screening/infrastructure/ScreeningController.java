package com.codigosintetico.llmport.screening.infrastructure;

import com.codigosintetico.llmport.screening.application.ScreeningService;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ScreeningController {

    private final ScreeningService screening;

    ScreeningController(ScreeningService screening) {
        this.screening = screening;
    }

    @GetMapping("/screenings/{transferId}")
    @Operation(summary = "Get the screening case of a transfer",
            description = "Decision, reason, policy clauses given to the model, prompt id and version, who answered")
    @ApiResponse(responseCode = "200", description = "The screening case")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    ScreeningCase findByTransferId(@PathVariable("transferId") String transferId) {
        return screening.findByTransferId(transferId);
    }
}

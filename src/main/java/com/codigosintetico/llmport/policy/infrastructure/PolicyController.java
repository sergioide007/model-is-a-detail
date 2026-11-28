package com.codigosintetico.llmport.policy.infrastructure;

import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PolicyController {

    private final PolicyService policies;

    PolicyController(PolicyService policies) {
        this.policies = policies;
    }

    @GetMapping("/policies/search")
    @Operation(summary = "Clauses nearest to a situation",
            description = "The same retrieval the screening agent uses before it asks the model")
    List<PolicyClause> clausesRelevantTo(
            @Parameter(description = "Free text describing the case") @RequestParam("situation") String situation) {
        return policies.relevantTo(situation);
    }
}

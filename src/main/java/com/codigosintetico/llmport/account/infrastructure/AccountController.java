package com.codigosintetico.llmport.account.infrastructure;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.account.domain.Account;
import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.shared.domain.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AccountController {

    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/accounts/{id}")
    @Operation(summary = "Get an account",
            description = "A customer sees only the accounts they own; analysts and operations see any. "
                    + "Seeded accounts: PE-001 (rosa), PE-002 (tornillo), PE-003 (luis)")
    @ApiResponse(responseCode = "200", description = "Holder and balance")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    AccountResponse find(@PathVariable("id") String id, @Parameter(hidden = true) Caller caller) {
        return AccountResponse.of(accounts.findFor(caller, id));
    }

    record AccountResponse(String id, String holder, Money balance) {

        static AccountResponse of(Account account) {
            return new AccountResponse(account.id(), account.holder(), account.balance());
        }
    }
}

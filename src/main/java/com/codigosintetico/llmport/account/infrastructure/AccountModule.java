package com.codigosintetico.llmport.account.infrastructure;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.account.domain.Account;
import com.codigosintetico.llmport.account.infrastructure.AccountProperties.Seed;
import com.codigosintetico.llmport.shared.application.UnitOfWork;
import com.codigosintetico.llmport.shared.domain.Money;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class AccountModule {

    @Bean
    AccountService accountService(SpringDataAccountRepository repository, UnitOfWork unitOfWork) {
        return new AccountService(new JpaAccountRepository(repository), unitOfWork);
    }

    @Bean
    ApplicationRunner openTheSeededAccountsAtStartup(AccountService accounts, AccountProperties properties) {
        return _ -> properties.seeds().stream().map(AccountModule::toAccount).forEach(accounts::openIfAbsent);
    }

    private static Account toAccount(Seed seed) {
        return Account.open(seed.id(), seed.holder(), seed.owner(), new Money(seed.balance(), seed.currency()));
    }
}

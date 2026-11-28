package com.codigosintetico.llmport.account.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataAccountRepository extends JpaRepository<AccountEntity, String> {
}

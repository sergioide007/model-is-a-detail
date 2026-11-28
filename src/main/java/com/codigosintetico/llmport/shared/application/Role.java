package com.codigosintetico.llmport.shared.application;

import java.util.Arrays;
import java.util.Optional;

public enum Role {
    CUSTOMER,
    COMPLIANCE_ANALYST,
    OPERATIONS;

    public static Optional<Role> named(String name) {
        return Arrays.stream(values()).filter(role -> role.name().equalsIgnoreCase(name)).findFirst();
    }
}

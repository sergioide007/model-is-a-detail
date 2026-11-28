package com.codigosintetico.llmport.shared.application;

import java.util.Set;

public record Caller(String id, Set<Role> roles) {

    public Caller {
        roles = Set.copyOf(roles);
    }

    public static Caller customer(String id) {
        return new Caller(id, Set.of(Role.CUSTOMER));
    }

    public boolean is(Role role) {
        return roles.contains(role);
    }

    public boolean seesEveryAccount() {
        return is(Role.COMPLIANCE_ANALYST) || is(Role.OPERATIONS);
    }
}

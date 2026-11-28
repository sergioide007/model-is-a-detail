package com.codigosintetico.llmport.shared.domain;

public class ConcurrentModification extends Conflict {

    public ConcurrentModification(String what) {
        super(what + " was modified by someone else");
    }
}

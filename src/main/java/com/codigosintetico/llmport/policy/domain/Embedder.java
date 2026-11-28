package com.codigosintetico.llmport.policy.domain;

public interface Embedder {

    Embedding embed(String text);
}

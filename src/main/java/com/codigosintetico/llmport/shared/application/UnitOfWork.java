package com.codigosintetico.llmport.shared.application;

public interface UnitOfWork {

    void run(Runnable work);
}

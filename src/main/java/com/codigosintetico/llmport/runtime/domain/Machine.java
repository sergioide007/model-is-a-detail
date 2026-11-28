package com.codigosintetico.llmport.runtime.domain;

public record Machine(int processors, long memoryBytes) {

    private static final long MEGABYTE = 1024L * 1024L;

    public long memoryMb() {
        return memoryBytes / MEGABYTE;
    }
}

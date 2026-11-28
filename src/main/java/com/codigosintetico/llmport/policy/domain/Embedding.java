package com.codigosintetico.llmport.policy.domain;

import java.util.stream.IntStream;

public record Embedding(float[] values) {

    public double similarityTo(Embedding other) {
        double magnitudes = magnitude() * other.magnitude();
        return magnitudes == 0 ? 0 : dot(other) / magnitudes;
    }

    private double dot(Embedding other) {
        return IntStream.range(0, values.length).mapToDouble(i -> values[i] * other.values[i]).sum();
    }

    private double magnitude() {
        return Math.sqrt(dot(this));
    }
}

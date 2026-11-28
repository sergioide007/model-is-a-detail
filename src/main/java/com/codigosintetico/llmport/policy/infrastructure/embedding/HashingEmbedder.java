package com.codigosintetico.llmport.policy.infrastructure.embedding;

import com.codigosintetico.llmport.policy.domain.Embedder;
import com.codigosintetico.llmport.policy.domain.Embedding;
import java.util.Locale;
import java.util.regex.Pattern;

public final class HashingEmbedder implements Embedder {

    private static final Pattern NOT_A_LETTER = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final int SHORTEST_MEANINGFUL_WORD = 4;

    private final int dimensions;

    public HashingEmbedder(int dimensions) {
        this.dimensions = dimensions;
    }

    @Override
    public Embedding embed(String text) {
        float[] values = new float[dimensions];
        NOT_A_LETTER.splitAsStream(text.toLowerCase(Locale.ROOT))
                .filter(word -> word.length() >= SHORTEST_MEANINGFUL_WORD)
                .forEach(word -> values[Math.floorMod(word.hashCode(), dimensions)]++);
        return new Embedding(values);
    }
}

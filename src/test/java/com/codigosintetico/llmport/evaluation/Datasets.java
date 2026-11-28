package com.codigosintetico.llmport.evaluation;

import java.io.InputStream;
import java.util.Objects;
import tools.jackson.databind.json.JsonMapper;

final class Datasets {

    private static final String FILE = "/evaluation/cases.json";

    private Datasets() {
    }

    static EvalDataset load(JsonMapper json) {
        InputStream file = Objects.requireNonNull(Datasets.class.getResourceAsStream(FILE), FILE);
        return json.readValue(file, EvalDataset.class);
    }
}

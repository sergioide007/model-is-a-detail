package com.codigosintetico.llmport.screening.infrastructure;

import com.codigosintetico.llmport.screening.domain.AssessmentParser;
import com.codigosintetico.llmport.screening.domain.MalformedAssessment;
import com.codigosintetico.llmport.screening.domain.ModelAssessment;
import com.codigosintetico.llmport.screening.domain.ModelVerdict;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class JacksonAssessmentParser implements AssessmentParser {

    private final JsonMapper json;

    public JacksonAssessmentParser(JsonMapper json) {
        this.json = json;
    }

    @Override
    public ModelAssessment parse(String modelAnswer) {
        try {
            JsonNode answer = json.readTree(jsonObjectIn(modelAnswer));
            ModelVerdict verdict = ModelVerdict.valueOf(answer.path("verdict").asString(""));
            return new ModelAssessment(verdict, answer.path("rationale").asString(""));
        } catch (JacksonException | IllegalArgumentException broken) {
            throw new MalformedAssessment("the answer breaks the output contract");
        }
    }

    private static String jsonObjectIn(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new MalformedAssessment("the answer contains no JSON object");
        }
        return text.substring(start, end + 1);
    }
}

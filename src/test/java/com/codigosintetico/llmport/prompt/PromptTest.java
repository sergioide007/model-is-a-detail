package com.codigosintetico.llmport.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codigosintetico.llmport.prompt.application.PromptService;
import com.codigosintetico.llmport.prompt.domain.RenderedPrompt;
import com.codigosintetico.llmport.prompt.domain.UnresolvedPlaceholder;
import com.codigosintetico.llmport.prompt.infrastructure.ClasspathPromptCatalog;
import com.codigosintetico.llmport.shared.domain.NotFound;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PromptTest {

    private final PromptService prompts = new PromptService(new ClasspathPromptCatalog(JsonMapper.builder().build()));

    @Test
    void prm1_thePromptIsLoadedFromItsVersionedJsonFile() {
        RenderedPrompt prompt = prompts.render("transfer-screening",
                Map.of("situation", "Transfer of 500 PEN", "policy", "[POL-03] usual activity"));

        assertThat(prompt.reference()).isEqualTo("transfer-screening@1.0.0");
        assertThat(prompt.user()).contains("Transfer of 500 PEN").contains("[POL-03]");
        assertThat(prompt.system()).contains("You never approve, reject or move money");
    }

    @Test
    void prm3_aMissingVariableFailsAtRenderTimeNotAtTheModel() {
        assertThatThrownBy(() -> prompts.render("transfer-screening", Map.of("situation", "x")))
                .isInstanceOf(UnresolvedPlaceholder.class).hasMessageContaining("policy");
    }

    @Test
    void prm1_anUnknownPromptIsReportedByName() {
        assertThatThrownBy(() -> prompts.render("no-such-prompt", Map.of()))
                .isInstanceOf(NotFound.class).hasMessageContaining("no-such-prompt");
    }
}

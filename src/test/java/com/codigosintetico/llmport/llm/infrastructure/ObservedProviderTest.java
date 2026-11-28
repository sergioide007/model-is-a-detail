package com.codigosintetico.llmport.llm.infrastructure;

import static com.codigosintetico.llmport.support.CapturedLogs.valueOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.infrastructure.provider.UnsupportedProvider;
import com.codigosintetico.llmport.support.CapturedLogs;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import org.junit.jupiter.api.Test;

class ObservedProviderTest {

    @Test
    void obs5_aFailingProviderIsAWarningThatCarriesNoCredential() {
        ObservedProvider nvidia = new ObservedProvider(
                new UnsupportedProvider("nvidia", "401 Unauthorized for Bearer nvapi-abcdefghijkl"));
        try (CapturedLogs logs = CapturedLogs.of("llm.provider")) {
            assertThatThrownBy(() -> nvidia.complete(new ChatRequest("system", "user", TaskTier.FAST)))
                    .isInstanceOf(LlmUnavailable.class);

            ILoggingEvent event = logs.only();
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(valueOf(event, "provider")).isEqualTo("nvidia");
            assertThat(valueOf(event, "error")).contains("[redacted]").doesNotContain("nvapi-");
        }
    }
}

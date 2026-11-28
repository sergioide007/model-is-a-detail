package com.codigosintetico.llmport.prompt.infrastructure;

import com.codigosintetico.llmport.prompt.application.PromptService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class PromptModule {

    @Bean
    PromptService promptService(JsonMapper json) {
        return new PromptService(new ClasspathPromptCatalog(json));
    }
}

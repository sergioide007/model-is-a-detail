package com.codigosintetico.llmport.screening.infrastructure;

import com.codigosintetico.llmport.policy.application.PolicyService;
import com.codigosintetico.llmport.prompt.application.PromptService;
import com.codigosintetico.llmport.screening.application.ScreeningAgent;
import com.codigosintetico.llmport.screening.application.ScreeningJournal;
import com.codigosintetico.llmport.screening.application.ScreeningService;
import com.codigosintetico.llmport.screening.domain.ScreeningCaseRepository;
import com.codigosintetico.llmport.screening.infrastructure.cases.InMemoryScreeningCaseRepository;
import com.codigosintetico.llmport.screening.infrastructure.cases.MongoScreeningCaseRepository;
import com.codigosintetico.llmport.usage.application.BudgetedLlm;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class ScreeningModule {

    @Bean
    ScreeningAgent screeningAgent(PolicyService policies, PromptService prompts, BudgetedLlm llm, JsonMapper json) {
        return new ScreeningAgent(policies, prompts, llm, new JacksonAssessmentParser(json));
    }

    @Bean
    ScreeningService screeningService(
            ScreeningAgent agent, ScreeningProperties properties, ScreeningCaseRepository cases, Clock clock) {
        return new ScreeningService(agent, properties.toPolicy(), cases, screeningJournal(), clock);
    }

    @Bean
    ScreeningJournal screeningJournal() {
        return new Slf4jScreeningJournal();
    }

    @Bean
    @ConditionalOnProperty(name = "storage.screening-cases", havingValue = "memory", matchIfMissing = true)
    ScreeningCaseRepository inMemoryScreeningCases() {
        return new InMemoryScreeningCaseRepository();
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "storage.screening-cases", havingValue = "mongo")
    MongoClient mongoClient(@Value("${storage.mongo.uri}") String uri) {
        return MongoClients.create(uri);
    }

    @Bean
    @ConditionalOnProperty(name = "storage.screening-cases", havingValue = "mongo")
    ScreeningCaseRepository mongoScreeningCases(MongoClient mongo, @Value("${storage.mongo.database}") String name) {
        return new MongoScreeningCaseRepository(mongo.getDatabase(name).getCollection("screening_cases"));
    }
}

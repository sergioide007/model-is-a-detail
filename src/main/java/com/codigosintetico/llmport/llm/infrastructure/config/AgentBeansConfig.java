package com.codigosintetico.llmport.llm.infrastructure.config;

import com.codigosintetico.llmport.llm.application.ports.in.ExecuteAgentLoopUseCase;
import com.codigosintetico.llmport.llm.application.ports.out.CaseFactsRepositoryPort;
import com.codigosintetico.llmport.llm.application.ports.out.LlmPort;
import com.codigosintetico.llmport.llm.application.ports.out.ToolExecutionPort;
import com.codigosintetico.llmport.llm.application.usecase.ExecuteAgentLoopUseCaseImpl;
import com.codigosintetico.llmport.llm.application.usecase.ReviewCodeUseCase;
import com.codigosintetico.llmport.llm.infrastructure.adapters.mcp.McpToolExecutionAdapter;
import com.codigosintetico.llmport.llm.infrastructure.adapters.persistence.InMemoryCaseFactsAdapter;
import com.codigosintetico.llmport.llm.infrastructure.adapters.provider.fake.FakeLlmAdapter;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class AgentBeansConfig {

    @Bean
    CaseFactsRepositoryPort caseFactsRepositoryPort() {
        return new InMemoryCaseFactsAdapter();
    }

    @Bean
    ToolExecutionPort toolExecutionPort() {
        return new McpToolExecutionAdapter(Map.of());
    }

    @Bean
    LlmPort agentLlmPort() {
        return new FakeLlmAdapter();
    }

    @Bean
    ExecuteAgentLoopUseCase executeAgentLoopUseCase(
            LlmPort agentLlmPort,
            ToolExecutionPort toolExecutionPort,
            CaseFactsRepositoryPort caseFactsRepositoryPort) {
        return new ExecuteAgentLoopUseCaseImpl(agentLlmPort, toolExecutionPort, caseFactsRepositoryPort);
    }

    @Bean
    ReviewCodeUseCase reviewCodeUseCase(ExecuteAgentLoopUseCase executeAgentLoopUseCase) {
        return new ReviewCodeUseCase(executeAgentLoopUseCase);
    }
}

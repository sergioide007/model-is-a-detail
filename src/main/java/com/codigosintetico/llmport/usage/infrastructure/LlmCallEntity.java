package com.codigosintetico.llmport.usage.infrastructure;

import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.usage.domain.LlmCall;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "llm_calls")
class LlmCallEntity {

    @Id
    @Column(length = 64, nullable = false)
    private String id;

    @Column(length = 64, nullable = false)
    private String provider;

    @Column(length = 120, nullable = false)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(length = 16, nullable = false)
    private TaskTier tier;

    @Column(name = "tokens_in", nullable = false)
    private int tokensIn;

    @Column(name = "tokens_out", nullable = false)
    private int tokensOut;

    @Column(name = "cost_usd", precision = 19, scale = 8, nullable = false)
    private BigDecimal costUsd;

    @Column(name = "called_at", nullable = false)
    private Instant calledAt;

    protected LlmCallEntity() {
    }

    static LlmCallEntity from(LlmCall call) {
        LlmCallEntity entity = new LlmCallEntity();
        entity.id = UUID.randomUUID().toString();
        entity.tier = call.tier();
        entity.costUsd = call.costUsd();
        entity.calledAt = call.at();
        entity.assignCompletion(call.completion());
        return entity;
    }

    private void assignCompletion(Completion completion) {
        this.provider = completion.provider();
        this.model = completion.model();
        this.tokensIn = completion.tokens().input();
        this.tokensOut = completion.tokens().output();
    }
}

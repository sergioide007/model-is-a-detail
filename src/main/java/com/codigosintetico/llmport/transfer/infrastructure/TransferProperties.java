package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.transfer.application.BatchLimits;
import com.codigosintetico.llmport.transfer.application.WorkLimits;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("transfer")
public record TransferProperties(
        WorkLimits screening, BatchLimits settlement, Duration idempotencyRetention, FollowLimits follow) {
}

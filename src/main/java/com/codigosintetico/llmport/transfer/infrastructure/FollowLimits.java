package com.codigosintetico.llmport.transfer.infrastructure;

import java.time.Duration;

public record FollowLimits(Duration reconcileEvery, Duration maxDuration, Duration maxWait) {

    Duration capped(Duration wait) {
        return wait.compareTo(maxWait) < 0 ? wait : maxWait;
    }
}

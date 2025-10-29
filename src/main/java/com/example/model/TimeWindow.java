package com.example.model;

import lombok.Builder;
import lombok.Data;

import java.time.Duration;
import java.time.Instant;

/**
 * Time window for a trading opportunity
 */
@Data
@Builder
public class TimeWindow {
    private final Instant opensAt;
    private final Instant closesAt;
    private final Duration duration;
    private final boolean isExpiring;       // Less than 30 minutes remaining
    
    public boolean isValid() {
        return Instant.now().isBefore(closesAt);
    }
    
    public Duration getRemainingTime() {
        return Duration.between(Instant.now(), closesAt);
    }
}

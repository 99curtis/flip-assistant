package com.example.model;

import com.example.model.enums.ExitType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

/**
 * Strategy for exiting a trading position
 */
@Data
@Builder
public class ExitStrategy {
    private final ExitType type;
    private final long triggerPrice;
    private final Instant triggerTime;
    private final double trailingStopPercent;
    private final boolean useTrailingStop;
    private final double maxHoldDurationHours;
    private final String exitCondition;
    private final int priority;                 // 1-5, 1 highest
}

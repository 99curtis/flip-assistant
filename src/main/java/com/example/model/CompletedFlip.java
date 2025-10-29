package com.example.model;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

/**
 * A completed flip for historical tracking
 */
@Data
@Builder
public class CompletedFlip {
    private final int itemId;
    private final String itemName;
    private final long buyPrice;
    private final long sellPrice;
    private final int quantity;
    private final long profitGP;
    private final double profitPercent;
    private final long holdDurationSeconds;
    private final Instant completedAt;
    private final double signalConfidence;
    private final String entryCondition;
    private final String exitReason;
    private final boolean success;
}

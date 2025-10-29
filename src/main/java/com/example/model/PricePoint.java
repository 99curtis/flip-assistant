package com.example.model;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

/**
 * Represents a single price data point in history
 */
@Data
@Builder
public class PricePoint {
    private final Instant timestamp;
    private final long buyPrice;
    private final long sellPrice;
    private final int margin;
    private final long volume;
    private final double momentum;
    private final double volatility;
}

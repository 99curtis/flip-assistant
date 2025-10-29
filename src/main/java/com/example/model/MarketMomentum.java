package com.example.model;

import com.example.model.enums.MarketPhase;
import com.example.model.enums.TrendStrength;
import com.example.model.enums.VolumePattern;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

/**
 * Market momentum and trend analysis
 */
@Data
@Builder
public class MarketMomentum {
    private final TrendStrength strength;
    private final double momentum;          // Positive or negative momentum value
    private final double acceleration;      // Rate of change in momentum
    private final VolumePattern volumePattern;
    private final MarketPhase phase;
    private final double volatility;
    private final boolean reversalLikely;
    private final Instant lastUpdated;
}

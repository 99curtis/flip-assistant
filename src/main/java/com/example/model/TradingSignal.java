package com.example.model;

import com.example.model.enums.RiskLevel;
import com.example.model.enums.SignalStrength;
import com.example.model.enums.SignalType;
import com.example.model.enums.SignalUrgency;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * A trading signal that tells the user what to do
 */
@Data
@Builder
public class TradingSignal {
    private final int itemId;
    private final String itemName;
    private final SignalType type;              // BUY/SELL/HOLD/EXIT
    private final SignalStrength strength;       // STRONG/MODERATE/WEAK
    private final SignalUrgency urgency;         // IMMEDIATE/HIGH/MEDIUM/LOW
    private final long recommendedBuyPrice;
    private final long recommendedSellPrice;
    private final int recommendedQuantity;
    private final long recommendedCapital;
    private final double expectedProfitGP;
    private final double expectedProfitPercent;
    private final String reasoning;              // Why this signal is generated
    private final Instant validUntil;            // Signal expires
    private final RiskLevel risk;
    private final int confidenceScore;           // 0-100 confidence
    private final int riskScore;                 // 0-100 risk score
    private final List<String> actionItems;      // Step-by-step what to do
    private final Instant createdAt;
}

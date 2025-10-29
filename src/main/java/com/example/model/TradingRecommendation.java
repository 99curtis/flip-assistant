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
 * A ranked trading recommendation with full analysis
 */
@Data
@Builder
public class TradingRecommendation {
    // Ranking info
    private int rank;                                // 1 = highest priority
    private double rankingScore;                     // 0-100 composite score
    
    // Item info
    private final int itemId;
    private final String itemName;
    
    // Signal info
    private final SignalType signalType;
    private final SignalStrength signalStrength;
    private final SignalUrgency signalUrgency;
    
    // Price info
    private final long buyPrice;
    private final long sellPrice;
    private final Instant lastBuyTime;               // Time of last buy price update
    private final Instant lastSellTime;              // Time of last sell price update
    private final int quantity;
    
    // Market data
    private final long dailyVolume;                  // 24h trading volume
    private final int geLimit;                       // GE buy limit
    
    // Profitability
    private final double expectedProfitGP;
    private final double expectedProfitPercent;
    
    // Risk assessment
    private final int confidenceScore;               // 0-100%
    private final RiskLevel riskLevel;
    private final int riskScore;                     // 0-100
    private final double riskRewardRatio;            // Reward:Risk ratio
    
    // Capital requirements
    private final long capitalRequired;
    private boolean executable;                      // Can user execute with available capital?
    
    // Reasoning and actions
    private final String reasoning;
    private final List<String> actionItems;
    
    // Timing
    private final Instant validUntil;                // When opportunity expires
    private final String timeWindow;                 // Human-readable time remaining
}

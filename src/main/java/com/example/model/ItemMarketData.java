package com.example.model;

import com.example.model.enums.TrendDirection;
import com.example.model.enums.VolumeLevel;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * Complete market data for a tradeable item
 */
@Data
@Builder
public class ItemMarketData {
    private final int itemId;
    private final String itemName;
    private final long lastBuyPrice;
    private final long lastSellPrice;
    private final Instant lastBuyTime;      // Time of last buy price update
    private final Instant lastSellTime;     // Time of last sell price update
    private final int margin;
    private final double marginPercentage;
    private final boolean taxExempt;           // Whether item is exempt from GE tax
    private final long volume;              // 24h trading volume
    private final int geLimit;              // GE buy limit
    private final Instant lastUpdated;
    private final List<PricePoint> priceHistory;
    
    // Enhanced market analysis
    private final MarketMomentum momentum;
    private final double volatility;
    private final TrendDirection shortTermTrend;   // 1 hour
    private final TrendDirection mediumTermTrend;  // 6 hours
    private final TrendDirection longTermTrend;    // 24 hours
    private final int competitorEstimate;          // Estimated other traders
    private final VolumeLevel liquidity;           // How fast can you exit
}

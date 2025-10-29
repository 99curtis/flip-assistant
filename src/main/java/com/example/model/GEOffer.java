package com.example.model;

import com.example.model.enums.GEOfferType;
import lombok.Builder;
import lombok.Data;
import net.runelite.api.GrandExchangeOfferState;

import java.time.Duration;
import java.time.Instant;

/**
 * Represents a current Grand Exchange offer
 * Used to track active buy/sell offers and suggest adjustments
 */
@Data
@Builder
public class GEOffer {
    private final int itemId;
    private final String itemName;
    private final GEOfferType offerType; // BUY or SELL
    private final int totalQuantity;
    private final int quantityTraded; // How many have traded so far
    private final long pricePerItem;
    private final GrandExchangeOfferState state;
    private final Instant placedAt;
    private long currentMarketPrice; // For comparison
    private boolean needsAdjustment; // Whether price should be adjusted
    
    /**
     * Get remaining quantity
     */
    public int getRemainingQuantity() {
        return totalQuantity - quantityTraded;
    }
    
    /**
     * Get time since offer was placed
     */
    public Duration getTimeSincePlaced() {
        return Duration.between(placedAt, Instant.now());
    }
    
    /**
     * Get time since placed in minutes
     */
    public long getMinutesSincePlaced() {
        return getTimeSincePlaced().toMinutes();
    }
    
    /**
     * Check if offer is stale (no movement in X minutes)
     */
    public boolean isStale(int thresholdMinutes) {
        return getMinutesSincePlaced() >= thresholdMinutes;
    }
    
    /**
     * Get progress percentage (0-100)
     */
    public double getProgressPercent() {
        if (totalQuantity == 0) return 0.0;
        return (quantityTraded * 100.0) / totalQuantity;
    }
    
    /**
     * Check if offer is active (buying/selling)
     */
    public boolean isActive() {
        return state == GrandExchangeOfferState.BUYING || 
               state == GrandExchangeOfferState.SELLING;
    }
}

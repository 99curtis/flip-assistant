package com.example.service;

import com.example.model.*;
import com.example.model.enums.*;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages trailing stop-loss adjustments for profitable positions
 * Automatically locks in profits as positions gain value
 */
@Slf4j
@Singleton
public class TrailingStopManager {
    
    // Trailing stop configuration
    private static final double TRAILING_STOP_ACTIVATION_PERCENT = 10.0; // Activate after 10% profit
    private static final double TRAILING_STOP_DISTANCE_PERCENT = 4.0;     // Keep 4% below current high
    private static final double AGGRESSIVE_TRAILING_DISTANCE = 3.0;       // For high-profit positions
    private static final double CONSERVATIVE_TRAILING_DISTANCE = 5.0;     // For volatile markets
    private static final double HIGH_PROFIT_THRESHOLD = 25.0;             // Switch to aggressive at 25% profit
    
    private final PositionManagerService positionManager;
    private final AlertManager alertManager;
    private final MarketConditionAnalyzer marketAnalyzer;
    
    // Track highest profit achieved for each position
    private final Map<Integer, Double> highestProfitPercent = new ConcurrentHashMap<>();
    private final Map<Integer, Long> highestPriceReached = new ConcurrentHashMap<>();
    private final Map<Integer, Instant> lastAdjustmentTime = new ConcurrentHashMap<>();
    
    // Minimum time between adjustments (to avoid spam)
    private static final long MIN_ADJUSTMENT_INTERVAL_SECONDS = 30;
    
    @Inject
    public TrailingStopManager(
            PositionManagerService positionManager,
            AlertManager alertManager,
            MarketConditionAnalyzer marketAnalyzer) {
        this.positionManager = positionManager;
        this.alertManager = alertManager;
        this.marketAnalyzer = marketAnalyzer;
    }
    
    /**
     * Check and update trailing stops for all active positions
     */
    public void updateTrailingStops() {
        List<FlipPosition> activePositions = positionManager.getActivePositions();
        
        for (FlipPosition position : activePositions) {
            checkAndAdjustTrailingStop(position);
        }
    }
    
    /**
     * Check and adjust trailing stop for a specific position
     */
    public void checkAndAdjustTrailingStop(FlipPosition position) {
        int itemId = position.getItemId();
        double currentProfitPercent = position.getCurrentProfitPercent();
        
        // Only activate trailing stops for profitable positions
        if (currentProfitPercent < TRAILING_STOP_ACTIVATION_PERCENT) {
            return;
        }
        
        // Check if position has trailing stop enabled
        if (position.getExitStrategy() == null || !position.getExitStrategy().isUseTrailingStop()) {
            // Enable trailing stop automatically when profit threshold reached
            enableTrailingStop(position);
        }
        
        // Track highest profit achieved
        Double previousHighest = highestProfitPercent.get(itemId);
        if (previousHighest == null || currentProfitPercent > previousHighest) {
            highestProfitPercent.put(itemId, currentProfitPercent);
            highestPriceReached.put(itemId, position.getCurrentMarketPrice());
            
            // Adjust trailing stop when new high is reached
            adjustTrailingStop(position);
        }
    }
    
    /**
     * Enable trailing stop for a position
     */
    private void enableTrailingStop(FlipPosition position) {
        ExitStrategy strategy = ExitStrategy.builder()
                .type(ExitType.STOP_LOSS)
                .useTrailingStop(true)
                .trailingStopPercent(TRAILING_STOP_DISTANCE_PERCENT)
                .triggerPrice(position.getCurrentMarketPrice())
                .triggerTime(Instant.now())
                .exitCondition("Profit protection - trailing stop activated")
                .priority(2)
                .maxHoldDurationHours(24.0)
                .build();
        
        position.setExitStrategy(strategy);
        
        log.info("Trailing stop enabled for {} at {:.1f}% profit",
                position.getItemName(), position.getCurrentProfitPercent());
        
        // Send notification
        queueTrailingStopActivationAlert(position);
    }
    
    /**
     * Adjust trailing stop to new level
     */
    private void adjustTrailingStop(FlipPosition position) {
        int itemId = position.getItemId();
        
        // Check if enough time has passed since last adjustment
        Instant lastAdjust = lastAdjustmentTime.get(itemId);
        if (lastAdjust != null) {
            long secondsSinceLastAdjust = Instant.now().getEpochSecond() - lastAdjust.getEpochSecond();
            if (secondsSinceLastAdjust < MIN_ADJUSTMENT_INTERVAL_SECONDS) {
                return; // Too soon to adjust again
            }
        }
        
        // Determine trailing distance based on profit level and market conditions
        double trailingDistance = calculateOptimalTrailingDistance(position);
        
        // Calculate new stop-loss price
        long currentPrice = position.getCurrentMarketPrice();
        long newStopLoss = (long)(currentPrice * (1.0 - trailingDistance / 100.0));
        
        // Only move stop-loss up, never down
        if (newStopLoss > position.getStopLossPrice()) {
            long oldStopLoss = position.getStopLossPrice();
            position.setStopLossPrice(newStopLoss);
            
            // Calculate profit locked in
            long profitPerUnit = newStopLoss - position.getBuyPrice();
            double lockedProfitPercent = ((double)profitPerUnit / position.getBuyPrice()) * 100.0;
            
            log.info("Trailing stop adjusted for {}: {} → {} (locking in {:.1f}% profit)",
                    position.getItemName(), oldStopLoss, newStopLoss, lockedProfitPercent);
            
            // Record adjustment time
            lastAdjustmentTime.put(itemId, Instant.now());
            
            // Send notification for significant adjustments
            if (lockedProfitPercent >= 15.0) {
                queueTrailingStopAdjustmentAlert(position, oldStopLoss, newStopLoss, lockedProfitPercent);
            }
            
            // Update position via position manager to record event
            positionManager.adjustTrailingStop(position);
        }
    }
    
    /**
     * Calculate optimal trailing distance based on market conditions
     */
    private double calculateOptimalTrailingDistance(FlipPosition position) {
        double currentProfit = position.getCurrentProfitPercent();
        
        // Use aggressive trailing for high-profit positions
        if (currentProfit >= HIGH_PROFIT_THRESHOLD) {
            log.debug("Using aggressive trailing distance ({:.1f}%) for {} at {:.1f}% profit",
                    AGGRESSIVE_TRAILING_DISTANCE, position.getItemName(), currentProfit);
            return AGGRESSIVE_TRAILING_DISTANCE;
        }
        
        // Use MarketConditionAnalyzer to check volatility and market conditions
        ItemMarketData marketData = ItemMarketData.builder()
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .lastBuyPrice(position.getCurrentMarketPrice())
                .lastSellPrice(position.getCurrentMarketPrice())
                .build();
        
        MarketMomentum momentum = marketAnalyzer.analyzeMarketCondition(marketData);
        
        // Use conservative trailing in volatile markets
        if (momentum.getVolatility() > 0.10) {
            log.debug("Using conservative trailing distance ({:.1f}%) for {} due to volatility ({:.2f})",
                    CONSERVATIVE_TRAILING_DISTANCE, position.getItemName(), momentum.getVolatility());
            return CONSERVATIVE_TRAILING_DISTANCE;
        }
        
        // Use tighter trailing if reversal likely
        if (momentum.isReversalLikely()) {
            log.debug("Using aggressive trailing distance ({:.1f}%) for {} - reversal likely",
                    AGGRESSIVE_TRAILING_DISTANCE, position.getItemName());
            return AGGRESSIVE_TRAILING_DISTANCE;
        }
        
        // Default trailing distance
        return TRAILING_STOP_DISTANCE_PERCENT;
    }
    
    /**
     * Queue alert when trailing stop is activated
     */
    private void queueTrailingStopActivationAlert(FlipPosition position) {
        String message = String.format(
                "🎯 Trailing Stop Activated: %s has reached %.1f%% profit. " +
                "Stop-loss will automatically adjust upward to lock in gains.",
                position.getItemName(),
                position.getCurrentProfitPercent()
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.PRICE_ABOVE)
                .urgency(AlertUrgency.MEDIUM)
                .title("Trailing Stop Activated")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of(
                        "Trailing stop will protect your profit automatically",
                        "Monitor position - you can manually exit anytime",
                        "Consider taking partial profits if desired"
                ))
                .playSound(false)
                .soundFile("")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Queue alert when trailing stop is significantly adjusted
     */
    private void queueTrailingStopAdjustmentAlert(FlipPosition position, long oldStopLoss, 
                                                   long newStopLoss, double lockedProfitPercent) {
        String message = String.format(
                "📈 Profit Secured: %s trailing stop adjusted from %,d to %,d gp. " +
                "Minimum profit now locked in: %.1f%%",
                position.getItemName(),
                oldStopLoss,
                newStopLoss,
                lockedProfitPercent
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.PRICE_ABOVE)
                .urgency(AlertUrgency.LOW)
                .title("Profit Locked In")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of(
                        String.format("Guaranteed minimum profit: %.1f%%", lockedProfitPercent),
                        "Position will auto-exit if price drops to stop-loss",
                        "Continue holding for more upside potential"
                ))
                .playSound(false)
                .soundFile("")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Get trailing stop statistics for a position
     */
    public TrailingStopStats getStats(int itemId) {
        return new TrailingStopStats(
                highestProfitPercent.getOrDefault(itemId, 0.0),
                highestPriceReached.getOrDefault(itemId, 0L),
                lastAdjustmentTime.get(itemId)
        );
    }
    
    /**
     * Clear tracking data for a position (called when position closes)
     */
    public void clearPositionTracking(int itemId) {
        highestProfitPercent.remove(itemId);
        highestPriceReached.remove(itemId);
        lastAdjustmentTime.remove(itemId);
        log.debug("Cleared trailing stop tracking for item {}", itemId);
    }
    
    /**
     * Reset all tracking data (for testing)
     */
    public void reset() {
        highestProfitPercent.clear();
        highestPriceReached.clear();
        lastAdjustmentTime.clear();
        log.debug("TrailingStopManager reset");
    }
    
    /**
     * Statistics about trailing stop for a position
     */
    public static class TrailingStopStats {
        public final double highestProfitPercent;
        public final long highestPriceReached;
        public final Instant lastAdjustment;
        
        public TrailingStopStats(double highestProfitPercent, long highestPriceReached, 
                                Instant lastAdjustment) {
            this.highestProfitPercent = highestProfitPercent;
            this.highestPriceReached = highestPriceReached;
            this.lastAdjustment = lastAdjustment;
        }
    }
}

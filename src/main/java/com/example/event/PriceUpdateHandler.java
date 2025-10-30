package com.example.event;

import com.example.model.*;
import com.example.model.enums.*;
import com.example.service.*;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.events.GameTick;
import net.runelite.client.eventbus.Subscribe;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles periodic price updates and re-evaluation of trading signals
 * Complements GameTickHandler by providing price-driven monitoring
 */
@Slf4j
@Singleton
public class PriceUpdateHandler {
    
    private static final int PRICE_UPDATE_INTERVAL_TICKS = 50; // Every 30 seconds (600ms * 50 = 30s)
    private static final int SIGNAL_REFRESH_INTERVAL_TICKS = 500; // Every 5 minutes (600ms * 500 = 300s)
    private static final long PRICE_CHANGE_THRESHOLD_PERCENT = 2; // Re-evaluate if price changes >2%
    
    private final PositionManagerService positionManager;
    private final AlertManager alertManager;
    
    private int tickCounter = 0;
    private int signalRefreshCounter = 0;
    
    // Cache last known prices to detect changes
    private final Map<Integer, Long> lastKnownPrices = new ConcurrentHashMap<>();
    
    // Track when signals were last generated
    private Instant lastSignalGenerationTime = Instant.EPOCH;
    
    @Inject
    public PriceUpdateHandler(
            PositionManagerService positionManager,
            AlertManager alertManager) {
        this.positionManager = positionManager;
        this.alertManager = alertManager;
    }
    
    /**
     * Subscribe to GameTick events to perform periodic price checks
     */
    @Subscribe
    public void onGameTick(GameTick event) {
        tickCounter++;
        signalRefreshCounter++;
        
        long startTime = System.currentTimeMillis();
        
        try {
            // Check prices every 30 seconds
            if (tickCounter >= PRICE_UPDATE_INTERVAL_TICKS) {
                checkPriceUpdates();
                tickCounter = 0;
            }
            
            // Refresh signals every 60 seconds
            if (signalRefreshCounter >= SIGNAL_REFRESH_INTERVAL_TICKS) {
                refreshTradingSignals();
                signalRefreshCounter = 0;
            }
            
        } catch (Exception e) {
            log.error("Error in price update handler", e);
        }
        
        long executionTime = System.currentTimeMillis() - startTime;
        if (executionTime > 10) {
            log.warn("PriceUpdateHandler took {}ms to execute", executionTime);
        }
    }
    
    /**
     * Check for price changes and re-evaluate affected positions
     */
    private void checkPriceUpdates() {
        List<FlipPosition> activePositions = positionManager.getActivePositions();
        
        if (activePositions.isEmpty()) {
            return;
        }
        
        log.debug("Checking price updates for {} active positions", activePositions.size());
        
        for (FlipPosition position : activePositions) {
            checkPositionPriceChange(position);
        }
    }
    
    /**
     * Check if a position's price has changed significantly
     */
    private void checkPositionPriceChange(FlipPosition position) {
        int itemId = position.getItemId();
        long currentPrice = position.getCurrentMarketPrice();
        Long lastKnownPrice = lastKnownPrices.get(itemId);
        
        // First time seeing this item
        if (lastKnownPrice == null) {
            lastKnownPrices.put(itemId, currentPrice);
            return;
        }
        
        // Calculate price change percentage
        double priceChangePercent = ((double)(currentPrice - lastKnownPrice) / lastKnownPrice) * 100.0;
        
        // If price changed significantly, re-evaluate position
        if (Math.abs(priceChangePercent) >= PRICE_CHANGE_THRESHOLD_PERCENT) {
            log.debug("Significant price change for {}: {:.2f}% (was {}, now {})",
                    position.getItemName(), priceChangePercent, lastKnownPrice, currentPrice);
            
            handleSignificantPriceChange(position, priceChangePercent);
            
            // Update cached price
            lastKnownPrices.put(itemId, currentPrice);
        }
    }
    
    /**
     * Handle a significant price change for a position
     */
    private void handleSignificantPriceChange(FlipPosition position, double priceChangePercent) {
        // Update position status with new price
        positionManager.updatePositionStatus(position, position.getCurrentMarketPrice());
        
        // Check if price change triggered stop-loss
        if (priceChangePercent < 0 && position.isStopLossTriggered()) {
            generatePriceDropAlert(position, priceChangePercent);
        }
        
        // Check if price change reached take-profit
        if (priceChangePercent > 0 && position.isTakeProfitTriggered()) {
            generateTakeProfitAlert(position, priceChangePercent);
        }
        
        // Check if we need to adjust trailing stops
        if (position.getCurrentProfitPercent() >= 10.0) {
            checkTrailingStopAdjustment(position);
        }
        
        // Re-evaluate exit conditions based on new price
        boolean shouldExit = positionManager.checkExitConditions(position);
        if (shouldExit) {
            generatePriceChangeExitAlert(position, priceChangePercent);
        }
    }
    
    /**
     * Generate alert for significant price drop
     */
    private void generatePriceDropAlert(FlipPosition position, double priceChangePercent) {
        String message = String.format(
                "⚠️ PRICE DROP ALERT: %s has dropped %.1f%% in the last 30 seconds. Current loss: %.1f%%",
                position.getItemName(),
                Math.abs(priceChangePercent),
                position.getCurrentProfitPercent()
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.STOP_LOSS)
                .urgency(AlertUrgency.CRITICAL)
                .title("Price Drop Alert")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of("Consider exiting position immediately"))
                .playSound(true)
                .soundFile("alert_critical")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Generate alert for take-profit reached
     */
    private void generateTakeProfitAlert(FlipPosition position, double priceChangePercent) {
        String message = String.format(
                "✅ TAKE PROFIT: %s has gained %.1f%% in the last 30 seconds. Current profit: %.1f%% (%,d gp)",
                position.getItemName(),
                priceChangePercent,
                position.getCurrentProfitPercent(),
                (long)position.getCurrentProfitGP()
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.TAKE_PROFIT)
                .urgency(AlertUrgency.HIGH)
                .title("Take Profit Target Reached")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of("Sell now to secure profit"))
                .playSound(true)
                .soundFile("alert_high")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Generate alert for exit recommendation based on price change
     */
    private void generatePriceChangeExitAlert(FlipPosition position, double priceChangePercent) {
        String direction = priceChangePercent > 0 ? "increased" : "decreased";
        
        String message = String.format(
                "📊 MARKET SHIFT: %s price has %s %.1f%%. Exit conditions met. Consider closing position.",
                position.getItemName(),
                direction,
                Math.abs(priceChangePercent)
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.EXIT_SIGNAL)
                .urgency(AlertUrgency.MEDIUM)
                .title("Exit Signal - Price Change")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of("Review position and consider exit"))
                .playSound(false)
                .soundFile("")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Check if trailing stop should be adjusted for a profitable position
     */
    private void checkTrailingStopAdjustment(FlipPosition position) {
        // Trailing stops are managed by position manager
        // This is a placeholder for future implementation
        // For now, just log that we should consider adjusting
        if (position.getCurrentProfitPercent() >= 15.0) {
            log.debug("Position {} has {}% profit - trailing stop should be adjusted",
                    position.getItemName(), position.getCurrentProfitPercent());
        }
    }
    
    /**
     * Refresh all trading signals based on current market conditions
     * Note: This is a placeholder for full signal refresh functionality
     * Full implementation requires market data fetching infrastructure
     */
    private void refreshTradingSignals() {
        long minutesSinceLastRefresh = (Instant.now().getEpochSecond() - 
                lastSignalGenerationTime.getEpochSecond()) / 60;
        
        if (minutesSinceLastRefresh < 1) {
            return; // Too soon to refresh
        }
        
        log.debug("Signal refresh triggered (last refresh: {} minutes ago)", minutesSinceLastRefresh);
        
        try {
            // Get active positions to re-evaluate
            List<FlipPosition> activePositions = positionManager.getActivePositions();
            
            if (activePositions.isEmpty()) {
                log.debug("No active positions to refresh signals for");
                return;
            }
            
            // Re-evaluate each position's status
            for (FlipPosition position : activePositions) {
                // Update position with current market price
                positionManager.updatePositionStatus(position, position.getCurrentMarketPrice());
                
                // Check if position still meets entry criteria
                boolean shouldExit = positionManager.checkExitConditions(position);
                if (shouldExit) {
                    log.debug("Position {} no longer meets criteria - exit recommended",
                            position.getItemName());
                }
            }
            
            lastSignalGenerationTime = Instant.now();
            log.debug("Signal refresh completed for {} positions", activePositions.size());
            
        } catch (Exception e) {
            log.error("Error refreshing trading signals", e);
        }
    }
    

    
    /**
     * Clear cached price data (useful for testing or reset)
     */
    public void clearPriceCache() {
        lastKnownPrices.clear();
        log.debug("Price cache cleared");
    }
    
    /**
     * Force a signal refresh (useful for manual triggers)
     */
    public void forceSignalRefresh() {
        log.debug("Forcing signal refresh");
        refreshTradingSignals();
    }
    
    /**
     * Get statistics about price monitoring
     */
    public PriceMonitoringStats getStats() {
        return new PriceMonitoringStats(
                lastKnownPrices.size(),
                lastSignalGenerationTime,
                tickCounter,
                signalRefreshCounter
        );
    }
    
    /**
     * Statistics about price monitoring activity
     */
    public static class PriceMonitoringStats {
        public final int trackedItems;
        public final Instant lastSignalRefresh;
        public final int ticksSinceLastPriceCheck;
        public final int ticksSinceLastSignalRefresh;
        
        public PriceMonitoringStats(int trackedItems, Instant lastSignalRefresh,
                                   int ticksSinceLastPriceCheck, int ticksSinceLastSignalRefresh) {
            this.trackedItems = trackedItems;
            this.lastSignalRefresh = lastSignalRefresh;
            this.ticksSinceLastPriceCheck = ticksSinceLastPriceCheck;
            this.ticksSinceLastSignalRefresh = ticksSinceLastSignalRefresh;
        }
    }
    
    /**
     * Reset handler state (for testing)
     */
    public void reset() {
        tickCounter = 0;
        signalRefreshCounter = 0;
        lastKnownPrices.clear();
        lastSignalGenerationTime = Instant.EPOCH;
        log.debug("PriceUpdateHandler reset");
    }
}

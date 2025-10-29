package com.example.event;

import com.example.model.Alert;
import com.example.model.FlipPosition;
import com.example.service.AlertManager;
import com.example.service.PositionManagerService;
import com.example.service.TrailingStopManager;
import com.example.service.MarketConditionMonitor;
import com.example.util.PerformanceMonitor;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.events.GameTick;
import net.runelite.client.eventbus.Subscribe;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Handles game tick events for real-time position monitoring
 * Runs every 600ms to check positions and trigger alerts
 */
@Slf4j
@Singleton
public class GameTickHandler {
    
    private final PositionManagerService positionManager;
    private final AlertManager alertManager;
    private final TrailingStopManager trailingStopManager;
    private final MarketConditionMonitor marketMonitor;
    
    private final PerformanceMonitor perfMonitor = PerformanceMonitor.getInstance();
    
    private int tickCounter = 0;
    private static final int POSITION_CHECK_INTERVAL = 1; // Check every tick
    private static final int ALERT_PROCESS_INTERVAL = 5; // Process alerts every 5 ticks (3 seconds)
    
    @Inject
    public GameTickHandler(PositionManagerService positionManager, 
                          AlertManager alertManager,
                          TrailingStopManager trailingStopManager,
                          MarketConditionMonitor marketMonitor) {
        this.positionManager = positionManager;
        this.alertManager = alertManager;
        this.trailingStopManager = trailingStopManager;
        this.marketMonitor = marketMonitor;
    }
    
    /**
     * Handle game tick - monitor all active positions
     */
    @Subscribe
    public void onGameTick(GameTick tick) {
        long startTime = System.nanoTime();
        tickCounter++;
        
        try {
            // Check positions every tick
            if (tickCounter % POSITION_CHECK_INTERVAL == 0) {
                checkActivePositions();
                trailingStopManager.updateTrailingStops();
                marketMonitor.checkMarketConditions();
            }
            
            // Process alert queue periodically
            if (tickCounter % ALERT_PROCESS_INTERVAL == 0) {
                alertManager.processAlertQueue();
            }
            
            // Log performance summary every 500 ticks (~5 minutes)
            if (tickCounter % 500 == 0) {
                perfMonitor.logPerformanceSummary();
            }
            
        } catch (Exception e) {
            log.error("Error in GameTick handler", e);
        }
        
        // Record performance
        long elapsedNanos = System.nanoTime() - startTime;
        long elapsedMs = elapsedNanos / 1_000_000;
        perfMonitor.recordGameTick(elapsedMs);
        
        if (elapsedMs > 5) {
            log.warn("GameTick handler took {}ms (target: <5ms)", elapsedMs);
        }
    }
    
    /**
     * Check all active positions for exit conditions
     */
    private void checkActivePositions() {
        List<FlipPosition> positions = positionManager.getActivePositions();
        
        if (positions.isEmpty()) {
            return;
        }
        
        for (FlipPosition position : positions) {
            try {
                checkPosition(position);
            } catch (Exception e) {
                log.error("Error checking position for item {}", position.getItemName(), e);
            }
        }
    }
    
    /**
     * Check a single position for exit conditions and alerts
     */
    private void checkPosition(FlipPosition position) {
        // Update position status (this will recalculate profit/loss, health, etc.)
        // Use current market price from the position
        positionManager.updatePositionStatus(position, position.getCurrentMarketPrice());
        
        // Check if stop-loss triggered
        if (position.isStopLossTriggered()) {
            alertManager.sendStopLossAlert(position);
            log.info("Stop-loss triggered for {}: current={}, stopLoss={}", 
                    position.getItemName(), 
                    position.getCurrentMarketPrice(), 
                    position.getStopLossPrice());
        }
        
        // Check if take-profit reached
        if (position.isTakeProfitTriggered()) {
            alertManager.sendTakeProfitAlert(position);
            log.info("Take-profit reached for {}: current={}, target={}", 
                    position.getItemName(), 
                    position.getCurrentMarketPrice(), 
                    position.getTakeProfitPrice());
        }
        
        // Check general exit conditions (time, market reversal, etc.)
        boolean shouldExit = positionManager.checkExitConditions(position);
        if (shouldExit) {
            String exitReason = determineExitReason(position);
            alertManager.sendExitAlert(position, exitReason);
            log.info("Exit condition met for {}: {}", position.getItemName(), exitReason);
        }
        
        // Check for position health warnings
        checkPositionHealth(position);
    }
    
    /**
     * Check position health and send warnings if needed
     */
    private void checkPositionHealth(FlipPosition position) {
        switch (position.getHealth()) {
            case CRITICAL:
                // Send critical alert if not already sent
                if (!wasRecentlyCritical(position)) {
                    Alert alert = Alert.builder()
                            .type(com.example.model.enums.AlertType.PRICE_BELOW)
                            .itemId(position.getItemId())
                            .itemName(position.getItemName())
                            .message(String.format("Position health CRITICAL: %s - Consider exiting", 
                                    position.getItemName()))
                            .urgency(com.example.model.enums.AlertUrgency.HIGH)
                            .createdAt(Instant.now())
                            .build();
                    alertManager.queueAlert(alert);
                }
                break;
                
            case MONITOR:
                // Log warning but don't spam alerts
                if (position.getCurrentProfitPercent() < -3.0) {
                    log.warn("Position {} needs monitoring: {}% loss", 
                            position.getItemName(), 
                            position.getCurrentProfitPercent());
                }
                break;
                
            case HEALTHY:
            default:
                // No action needed
                break;
        }
    }
    
    /**
     * Determine the specific exit reason for a position
     */
    private String determineExitReason(FlipPosition position) {
        // Check time held
        Duration holdDuration = Duration.between(position.getPositionOpenedAt(), Instant.now());
        long hoursHeld = holdDuration.toHours();
        
        if (hoursHeld > 24) {
            return String.format("Position held too long (%d hours)", hoursHeld);
        }
        
        // Check if approaching stop-loss
        if (position.getCurrentMarketPrice() <= position.getStopLossPrice() * 1.02) {
            return "Approaching stop-loss threshold";
        }
        
        // Check profit stagnation
        if (position.getCurrentProfitPercent() < 1.0 && hoursHeld > 6) {
            return "Profit stagnant - opportunity cost";
        }
        
        return "Market conditions unfavorable";
    }
    
    /**
     * Check if position was recently marked as critical (to avoid spam)
     */
    private boolean wasRecentlyCritical(FlipPosition position) {
        // In a real implementation, track last critical alert time
        // For now, just check if we've sent any recent alerts
        List<Alert> recentAlerts = alertManager.getRecentAlerts(10);
        
        return recentAlerts.stream()
                .anyMatch(alert -> 
                        alert.getItemId() == position.getItemId() &&
                        alert.getUrgency() == com.example.model.enums.AlertUrgency.HIGH &&
                        Duration.between(alert.getCreatedAt(), Instant.now()).toMinutes() < 5);
    }
    
    /**
     * Reset the tick counter (useful for testing)
     */
    public void reset() {
        tickCounter = 0;
    }
}

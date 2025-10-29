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
 * Monitors market conditions for active positions and detects significant changes
 * Updates position risk levels based on momentum shifts and trend reversals
 */
@Slf4j
@Singleton
public class MarketConditionMonitor {
    
    private final PositionManagerService positionManager;
    private final MarketConditionAnalyzer marketAnalyzer;
    private final AlertManager alertManager;
    
    // Track previous market conditions to detect changes
    private final Map<Integer, MarketConditionSnapshot> previousConditions = new ConcurrentHashMap<>();
    
    // Monitoring intervals
    private static final int CONDITION_CHECK_INTERVAL_TICKS = 25; // Every 15 seconds
    private int tickCounter = 0;
    
    @Inject
    public MarketConditionMonitor(
            PositionManagerService positionManager,
            MarketConditionAnalyzer marketAnalyzer,
            AlertManager alertManager) {
        this.positionManager = positionManager;
        this.marketAnalyzer = marketAnalyzer;
        this.alertManager = alertManager;
    }
    
    /**
     * Check market conditions for all active positions
     * Should be called periodically (e.g., every 15 seconds)
     */
    public void checkMarketConditions() {
        tickCounter++;
        
        if (tickCounter < CONDITION_CHECK_INTERVAL_TICKS) {
            return;
        }
        
        tickCounter = 0;
        
        List<FlipPosition> activePositions = positionManager.getActivePositions();
        
        if (activePositions.isEmpty()) {
            return;
        }
        
        log.debug("Checking market conditions for {} active positions", activePositions.size());
        
        for (FlipPosition position : activePositions) {
            try {
                analyzePositionMarketCondition(position);
            } catch (Exception e) {
                log.error("Error analyzing market condition for {}", position.getItemName(), e);
            }
        }
    }
    
    /**
     * Analyze market condition for a specific position
     */
    private void analyzePositionMarketCondition(FlipPosition position) {
        int itemId = position.getItemId();
        
        // Get current market snapshot
        MarketConditionSnapshot current = captureMarketSnapshot(position);
        
        if (current == null) {
            return;
        }
        
        // Get previous snapshot
        MarketConditionSnapshot previous = previousConditions.get(itemId);
        
        if (previous != null) {
            // Detect changes
            detectMomentumChange(position, previous, current);
            detectTrendReversal(position, previous, current);
            detectVolumeChange(position, previous, current);
            updatePositionRiskLevel(position, current);
        }
        
        // Store current as previous for next check
        previousConditions.put(itemId, current);
    }
    
    /**
     * Capture current market condition snapshot
     */
    private MarketConditionSnapshot captureMarketSnapshot(FlipPosition position) {
        try {
            // Use MarketConditionAnalyzer to get accurate market analysis
            ItemMarketData marketData = ItemMarketData.builder()
                    .itemId(position.getItemId())
                    .itemName(position.getItemName())
                    .lastBuyPrice(position.getCurrentMarketPrice())
                    .lastSellPrice(position.getCurrentMarketPrice())
                    .build();
            
            MarketMomentum momentum = marketAnalyzer.analyzeMarketCondition(marketData);
            double trendValue = momentum.getMomentum(); // Use momentum as trend value
            
            return new MarketConditionSnapshot(
                    Instant.now(),
                    position.getCurrentMarketPrice(),
                    momentum.getMomentum(),
                    trendValue,
                    momentum.getVolatility(),
                    position.getHealth()
            );
        } catch (Exception e) {
            log.warn("Failed to capture market snapshot for {}", position.getItemName(), e);
            return null;
        }
    }
    
    /**
     * Detect significant momentum changes
     */
    private void detectMomentumChange(FlipPosition position, 
                                     MarketConditionSnapshot previous, 
                                     MarketConditionSnapshot current) {
        double momentumChange = Math.abs(current.momentum - previous.momentum);
        
        // Log snapshot details for debugging
        log.debug("Market snapshot for {} at {}: price={}, momentum={}, health={}",
                position.getItemName(), current.timestamp, current.price, 
                current.momentum, current.health);
        
        // Significant momentum shift detected
        if (momentumChange > 0.3) {
            String direction = current.momentum > previous.momentum ? "accelerating" : "decelerating";
            
            log.info("Momentum change detected for {}: {} (change: {:.2f})",
                    position.getItemName(), direction, momentumChange);
            
            // Generate alert for significant changes
            if (momentumChange > 0.5) {
                queueMomentumChangeAlert(position, direction, momentumChange);
            }
        }
    }
    
    /**
     * Detect trend reversals
     */
    private void detectTrendReversal(FlipPosition position,
                                    MarketConditionSnapshot previous,
                                    MarketConditionSnapshot current) {
        // Check if trend direction changed
        boolean trendReversed = (previous.trend > 0 && current.trend < 0) ||
                               (previous.trend < 0 && current.trend > 0);
        
        if (trendReversed) {
            String newDirection = current.trend > 0 ? "BULLISH" : "BEARISH";
            
            log.warn("Trend reversal detected for {}: now {}", 
                    position.getItemName(), newDirection);
            
            queueTrendReversalAlert(position, newDirection, previous.trend, current.trend);
            
            // Update position health based on reversal impact
            if (position.getCurrentProfitPercent() > 0 && current.trend < 0) {
                // Profitable position turning bearish - increase caution
                log.warn("{} is profitable but trend reversed bearish - consider exit",
                        position.getItemName());
            }
        }
    }
    
    /**
     * Detect volume pattern changes
     */
    private void detectVolumeChange(FlipPosition position,
                                   MarketConditionSnapshot previous,
                                   MarketConditionSnapshot current) {
        double volatilityChange = Math.abs(current.volatility - previous.volatility);
        
        // Significant volatility increase
        if (volatilityChange > 0.05 && current.volatility > 0.15) {
            log.info("High volatility detected for {}: {:.2f}%",
                    position.getItemName(), current.volatility * 100);
            
            queueVolatilityAlert(position, current.volatility);
        }
    }
    
    /**
     * Update position risk level based on current market conditions
     */
    private void updatePositionRiskLevel(FlipPosition position, MarketConditionSnapshot snapshot) {
        PositionHealth oldHealth = position.getHealth();
        PositionHealth newHealth = evaluateHealth(position, snapshot);
        
        if (newHealth != oldHealth && newHealth.ordinal() > oldHealth.ordinal()) {
            // Health deteriorated
            position.setHealth(newHealth);
            
            log.warn("Position health downgraded for {}: {} → {}",
                    position.getItemName(), oldHealth, newHealth);
            
            queueHealthDegradationAlert(position, oldHealth, newHealth);
        }
    }
    
    /**
     * Evaluate position health based on market conditions
     */
    private PositionHealth evaluateHealth(FlipPosition position, MarketConditionSnapshot snapshot) {
        int riskScore = 0;
        
        // High volatility increases risk
        if (snapshot.volatility > 0.15) {
            riskScore += 2;
        } else if (snapshot.volatility > 0.10) {
            riskScore += 1;
        }
        
        // Bearish trend increases risk
        if (snapshot.trend < -0.5) {
            riskScore += 2;
        } else if (snapshot.trend < 0) {
            riskScore += 1;
        }
        
        // Negative momentum increases risk
        if (snapshot.momentum < -0.3) {
            riskScore += 1;
        }
        
        // Current loss increases risk
        if (position.getCurrentProfitPercent() < -5.0) {
            riskScore += 2;
        } else if (position.getCurrentProfitPercent() < 0) {
            riskScore += 1;
        }
        
        // Determine health level
        if (riskScore >= 5) {
            return PositionHealth.CRITICAL;
        } else if (riskScore >= 3) {
            return PositionHealth.MONITOR;
        } else {
            return PositionHealth.HEALTHY;
        }
    }
    
    /**
     * Queue alert for momentum change
     */
    private void queueMomentumChangeAlert(FlipPosition position, String direction, double change) {
        String message = String.format(
                "📊 Momentum Shift: %s is %s rapidly (change: %.1f%%). Monitor position closely.",
                position.getItemName(),
                direction,
                change * 100
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.MARKET_REVERSAL)
                .urgency(AlertUrgency.MEDIUM)
                .title("Momentum Change Detected")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of(
                        "Monitor position closely for further changes",
                        "Consider tightening stop-loss if momentum turns negative",
                        "Be ready to exit if conditions worsen"
                ))
                .playSound(false)
                .soundFile("")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Queue alert for trend reversal
     */
    private void queueTrendReversalAlert(FlipPosition position, String newDirection, 
                                        double oldTrend, double newTrend) {
        AlertUrgency urgency = position.getCurrentProfitPercent() > 0 ? 
                AlertUrgency.HIGH : AlertUrgency.CRITICAL;
        
        String message = String.format(
                "⚠️ TREND REVERSAL: %s trend changed to %s (%.2f → %.2f). Review position immediately.",
                position.getItemName(),
                newDirection,
                oldTrend,
                newTrend
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.MARKET_REVERSAL)
                .urgency(urgency)
                .title("Trend Reversal Detected")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of(
                        "⚠️ IMMEDIATE ACTION: Review position",
                        newDirection.equals("BEARISH") ? 
                                "Consider exiting to protect profits" : 
                                "Monitor for potential opportunity",
                        "Adjust stop-loss if needed"
                ))
                .playSound(true)
                .soundFile("alert_high")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Queue alert for high volatility
     */
    private void queueVolatilityAlert(FlipPosition position, double volatility) {
        String message = String.format(
                "📈 High Volatility: %s is experiencing high volatility (%.1f%%). Price swings expected.",
                position.getItemName(),
                volatility * 100
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.VOLUME_SPIKE)
                .urgency(AlertUrgency.LOW)
                .title("High Volatility Alert")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of(
                        "Expect price fluctuations",
                        "Consider wider stop-loss to avoid premature exit",
                        "Be patient - volatility can create opportunities"
                ))
                .playSound(false)
                .soundFile("")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Queue alert for position health degradation
     */
    private void queueHealthDegradationAlert(FlipPosition position, 
                                            PositionHealth oldHealth, 
                                            PositionHealth newHealth) {
        AlertUrgency urgency = newHealth == PositionHealth.CRITICAL ? 
                AlertUrgency.CRITICAL : AlertUrgency.HIGH;
        
        String message = String.format(
                "⚠️ Position Health Alert: %s health downgraded from %s to %s. Market conditions deteriorating.",
                position.getItemName(),
                oldHealth,
                newHealth
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.MARKET_REVERSAL)
                .urgency(urgency)
                .title("Position Health Downgraded")
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .positionId(0)
                .recommendedActions(List.of(
                        newHealth == PositionHealth.CRITICAL ?
                                "CRITICAL: Consider immediate exit" :
                                "Monitor closely - be ready to exit",
                        "Review stop-loss level",
                        "Check current market conditions"
                ))
                .playSound(newHealth == PositionHealth.CRITICAL)
                .soundFile(newHealth == PositionHealth.CRITICAL ? "alert_critical" : "alert_high")
                .autoExecute(false)
                .createdAt(Instant.now())
                .build();
        
        alertManager.queueAlert(alert);
    }
    
    /**
     * Clear tracking for a position (called when position closes)
     */
    public void clearPositionTracking(int itemId) {
        previousConditions.remove(itemId);
        log.debug("Cleared market condition tracking for item {}", itemId);
    }
    
    /**
     * Reset monitor (for testing)
     */
    public void reset() {
        previousConditions.clear();
        tickCounter = 0;
        log.debug("MarketConditionMonitor reset");
    }
    
    /**
     * Snapshot of market conditions at a point in time
     */
    private static class MarketConditionSnapshot {
        final Instant timestamp;
        final long price;
        final double momentum;
        final double trend;
        final double volatility;
        final PositionHealth health;
        
        MarketConditionSnapshot(Instant timestamp, long price, double momentum, 
                              double trend, double volatility, PositionHealth health) {
            this.timestamp = timestamp;
            this.price = price;
            this.momentum = momentum;
            this.trend = trend;
            this.volatility = volatility;
            this.health = health;
        }
    }
}

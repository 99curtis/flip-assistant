package com.example.service;

import com.example.model.*;
import com.example.model.enums.*;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for managing and monitoring active trading positions
 */
@Slf4j
@Singleton
public class PositionManagerService {
    
    private final Map<Integer, FlipPosition> activePositions = new ConcurrentHashMap<>();
    private final MarketConditionAnalyzer marketConditionAnalyzer;
    private final TechnicalAnalysisService technicalAnalysisService;
    
    // Configuration defaults (should come from config in production)
    private static final double DEFAULT_STOP_LOSS_PERCENT = 7.0;
    private static final double DEFAULT_TAKE_PROFIT_PERCENT = 20.0;
    private static final double TRAILING_STOP_PERCENT = 4.0;
    private static final double TRAILING_STOP_ACTIVATION = 10.0; // Activate after 10% profit
    private static final long MAX_HOLD_DURATION_HOURS = 24;
    
    @Inject
    public PositionManagerService(MarketConditionAnalyzer marketConditionAnalyzer,
                                   TechnicalAnalysisService technicalAnalysisService) {
        this.marketConditionAnalyzer = marketConditionAnalyzer;
        this.technicalAnalysisService = technicalAnalysisService;
    }
    
    /**
     * Track a new position
     */
    public void trackPosition(FlipPosition position) {
        // Calculate stop-loss and take-profit if not set
        if (position.getStopLossPrice() == 0) {
            long stopLoss = calculateStopLoss(position);
            position.setStopLossPrice(stopLoss);
        }
        
        if (position.getTakeProfitPrice() == 0) {
            long takeProfit = calculateTakeProfit(position);
            position.setTakeProfitPrice(takeProfit);
        }
        
        // Set initial health
        position.setHealth(PositionHealth.HEALTHY);
        
        // Create entry event
        PositionEvent entryEvent = PositionEvent.builder()
                .eventType("OPENED")
                .eventTime(Instant.now())
                .price(position.getBuyPrice())
                .profitGP(0.0)
                .profitPercent(0.0)
                .message(String.format("Position opened: %d x %s at %,d gp",
                        position.getQuantity(), position.getItemName(), position.getBuyPrice()))
                .build();
        
        position.getEvents().add(entryEvent);
        
        // Add to tracking
        activePositions.put(position.getItemId(), position);
        log.info("Now tracking position: {} x {} (ID: {})", 
                position.getQuantity(), position.getItemName(), position.getItemId());
    }
    
    /**
     * Update position status with current market price
     */
    public void updatePositionStatus(FlipPosition position, long currentMarketPrice) {
        position.setCurrentMarketPrice(currentMarketPrice);
        
        // Calculate current profit/loss
        long invested = position.getBuyPrice() * position.getQuantity();
        long currentValue = currentMarketPrice * position.getQuantity();
        double profitGP = currentValue - invested;
        double profitPercent = (profitGP / invested) * 100.0;
        
        position.setCurrentProfitGP(profitGP);
        position.setCurrentProfitPercent(profitPercent);
        
        // Check if trailing stop should be activated
        if (profitPercent >= TRAILING_STOP_ACTIVATION && position.getExitStrategy() != null &&
            position.getExitStrategy().isUseTrailingStop()) {
            adjustTrailingStop(position);
        }
        
        // Update position health
        PositionHealth health = evaluatePositionHealth(position);
        if (health != position.getHealth()) {
            position.setHealth(health);
            
            PositionEvent healthEvent = PositionEvent.builder()
                    .eventType("HEALTH_CHANGE")
                    .eventTime(Instant.now())
                    .price(currentMarketPrice)
                    .profitGP(profitGP)
                    .profitPercent(profitPercent)
                    .message(String.format("Health changed to: %s", health))
                    .build();
            
            position.getEvents().add(healthEvent);
        }
        
        // Check exit conditions
        checkExitConditions(position);
    }
    
    /**
     * Check if position should be exited
     */
    public boolean checkExitConditions(FlipPosition position) {
        // Stop-loss triggered
        if (position.getCurrentMarketPrice() <= position.getStopLossPrice()) {
            triggerStopLoss(position);
            return true;
        }
        
        // Take-profit triggered
        if (position.getCurrentMarketPrice() >= position.getTakeProfitPrice()) {
            triggerTakeProfit(position);
            return true;
        }
        
        // Time limit exceeded
        long hoursSinceEntry = (Instant.now().getEpochSecond() - 
                                position.getPositionOpenedAt().getEpochSecond()) / 3600;
        if (hoursSinceEntry >= MAX_HOLD_DURATION_HOURS) {
            triggerTimeExit(position);
            return true;
        }
        
        // Use MarketConditionAnalyzer to check if market conditions favor exit
        ItemMarketData marketData = ItemMarketData.builder()
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .lastBuyPrice(position.getCurrentMarketPrice())
                .lastSellPrice(position.getCurrentMarketPrice())
                .build();
        
        if (marketConditionAnalyzer.isGoodExitPoint(marketData)) {
            log.info("Market conditions suggest exiting position for {}", position.getItemName());
            // Don't force exit but mark health as MONITOR to alert user
            if (position.getHealth() == PositionHealth.HEALTHY) {
                position.setHealth(PositionHealth.MONITOR);
            }
        }
        
        // Position health critical
        if (position.getHealth() == PositionHealth.CRITICAL) {
            // Could trigger exit here or just alert
            log.warn("Position {} health is CRITICAL", position.getItemName());
        }
        
        return false;
    }
    
    /**
     * Calculate stop-loss price
     */
    public long calculateStopLoss(FlipPosition position) {
        double stopLossPercent = DEFAULT_STOP_LOSS_PERCENT;
        
        // Adjust based on volatility using TechnicalAnalysisService
        ItemMarketData marketData = ItemMarketData.builder()
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .lastBuyPrice(position.getBuyPrice())
                .lastSellPrice(position.getBuyPrice())
                .build();
        
        TechnicalIndicators indicators = technicalAnalysisService.calculateIndicators(marketData);
        if (indicators != null && indicators.getAtr() > 0) {
            // Widen stop-loss in volatile markets (ATR as percentage of price)
            double volatility = indicators.getAtr() / position.getBuyPrice();
            stopLossPercent = DEFAULT_STOP_LOSS_PERCENT * (1 + volatility);
            log.debug("Adjusted stop-loss to {:.1f}% based on ATR volatility", stopLossPercent);
        }
        
        return (long)(position.getBuyPrice() * (1.0 - stopLossPercent / 100.0));
    }
    
    /**
     * Calculate take-profit price
     */
    public long calculateTakeProfit(FlipPosition position) {
        double takeProfitPercent = DEFAULT_TAKE_PROFIT_PERCENT;
        
        // Adjust based on market trend using TechnicalAnalysisService
        ItemMarketData marketData = ItemMarketData.builder()
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .lastBuyPrice(position.getBuyPrice())
                .lastSellPrice(position.getBuyPrice())
                .build();
        
        TechnicalIndicators indicators = technicalAnalysisService.calculateIndicators(marketData);
        if (indicators != null && indicators.getMomentum() > 10) {
            // Set higher take-profit in strong uptrend
            takeProfitPercent = DEFAULT_TAKE_PROFIT_PERCENT * 1.5;
            log.debug("Adjusted take-profit to {:.1f}% based on strong momentum", takeProfitPercent);
        }
        
        return (long)(position.getBuyPrice() * (1.0 + takeProfitPercent / 100.0));
    }
    
    /**
     * Adjust trailing stop as position becomes profitable
     */
    public void adjustTrailingStop(FlipPosition position) {
        // Trailing stop: keep stop-loss at X% below current price
        long newStopLoss = (long)(position.getCurrentMarketPrice() * 
                                  (1.0 - TRAILING_STOP_PERCENT / 100.0));
        
        // Only move stop-loss up, never down
        if (newStopLoss > position.getStopLossPrice()) {
            long oldStopLoss = position.getStopLossPrice();
            position.setStopLossPrice(newStopLoss);
            
            PositionEvent trailingStopEvent = PositionEvent.builder()
                    .eventType("TRAILING_STOP_ADJUSTED")
                    .eventTime(Instant.now())
                    .price(position.getCurrentMarketPrice())
                    .profitGP(position.getCurrentProfitGP())
                    .profitPercent(position.getCurrentProfitPercent())
                    .message(String.format("Trailing stop adjusted: %,d → %,d", 
                            oldStopLoss, newStopLoss))
                    .build();
            
            position.getEvents().add(trailingStopEvent);
            
            log.info("Trailing stop adjusted for {}: {} → {}", 
                    position.getItemName(), oldStopLoss, newStopLoss);
        }
    }
    
    /**
     * Generate exit alert for a position
     */
    public PriceAlert generateExitAlert(FlipPosition position, String reason) {
        AlertUrgency urgency;
        
        if (reason.contains("STOP-LOSS")) {
            urgency = AlertUrgency.CRITICAL;
        } else if (reason.contains("TAKE-PROFIT")) {
            urgency = AlertUrgency.HIGH;
        } else {
            urgency = AlertUrgency.MEDIUM;
        }
        
        List<String> actions = new ArrayList<>();
        actions.add(String.format("SELL %d x %s", position.getQuantity(), position.getItemName()));
        actions.add(String.format("Market: %,d gp", position.getCurrentMarketPrice()));
        
        return PriceAlert.builder()
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .type(AlertType.EXIT_SIGNAL)
                .triggerPrice(position.getCurrentMarketPrice())
                .triggerPercentage(position.getCurrentProfitPercent())
                .triggered(true)
                .triggeredAt(Instant.now())
                .urgency(urgency)
                .message(reason)
                .recommendedActions(actions)
                .autoExecute(false)
                .build();
    }
    
    /**
     * Recommend position size based on market data and capital
     */
    public int recommendPositionSize(ItemMarketData data, long availableCapital, 
                                     RiskProfile riskProfile) {
        // Base allocation based on risk profile
        double allocationPercent;
        switch (riskProfile) {
            case CONSERVATIVE:
                allocationPercent = 0.10; // 10%
                break;
            case AGGRESSIVE:
                allocationPercent = 0.30; // 30%
                break;
            case MODERATE:
            default:
                allocationPercent = 0.20; // 20%
                break;
        }
        
        // Adjust based on item risk
        if (data.getVolatility() > 0.15) {
            allocationPercent *= 0.5; // Halve for high volatility
        }
        
        // Adjust based on liquidity
        if (data.getLiquidity() == VolumeLevel.LOW || 
            data.getLiquidity() == VolumeLevel.VERY_LOW) {
            allocationPercent *= 0.75;
        }
        
        // Calculate quantity
        long recommendedCapital = (long)(availableCapital * allocationPercent);
        int quantity = (int)(recommendedCapital / data.getLastBuyPrice());
        
        // Respect GE limit
        quantity = Math.min(quantity, data.getGeLimit());
        
        // Minimum viable quantity
        if (data.getLastBuyPrice() > 100000) {
            quantity = Math.max(quantity, 1);
        } else {
            quantity = Math.max(quantity, 10);
        }
        
        return quantity;
    }
    
    /**
     * Evaluate position health
     */
    public PositionHealth evaluatePositionHealth(FlipPosition position) {
        int healthScore = 100; // Start at 100
        
        // Check profit/loss
        if (position.getCurrentProfitPercent() < -5.0) {
            healthScore -= 30; // Losing money
        } else if (position.getCurrentProfitPercent() < 0) {
            healthScore -= 15; // Small loss
        } else if (position.getCurrentProfitPercent() > 15.0) {
            healthScore += 10; // Good profit
        }
        
        // Check time held
        long hoursSinceEntry = (Instant.now().getEpochSecond() - 
                                position.getPositionOpenedAt().getEpochSecond()) / 3600;
        if (hoursSinceEntry > 20) {
            healthScore -= 20; // Held too long
        } else if (hoursSinceEntry > 16) {
            healthScore -= 10;
        }
        
        // Check proximity to stop-loss
        if (position.getCurrentMarketPrice() <= position.getStopLossPrice()) {
            healthScore -= 50; // At or below stop-loss
        } else {
            double distanceFromStopLoss = ((double)(position.getCurrentMarketPrice() - 
                    position.getStopLossPrice()) / position.getBuyPrice()) * 100.0;
            if (distanceFromStopLoss < 2.0) {
                healthScore -= 25; // Very close to stop-loss
            }
        }
        
        // Determine health level
        if (healthScore < 30) {
            return PositionHealth.CRITICAL;
        } else if (healthScore < 60) {
            return PositionHealth.MONITOR;
        } else {
            return PositionHealth.HEALTHY;
        }
    }
    
    /**
     * Monitor all active positions
     */
    public List<PriceAlert> monitorAllPositions() {
        List<PriceAlert> alerts = new ArrayList<>();
        
        for (FlipPosition position : activePositions.values()) {
            // Update would happen with real market data
            // For now, just check exit conditions
            if (checkExitConditions(position)) {
                // Position needs to exit
                String reason = determineExitReason(position);
                PriceAlert alert = generateExitAlert(position, reason);
                alerts.add(alert);
            }
        }
        
        return alerts;
    }
    
    /**
     * Force exit a position
     */
    public void forceExitPosition(int itemId, String reason) {
        FlipPosition position = activePositions.get(itemId);
        if (position != null) {
            position.setSellStatus(PositionStatus.CLOSED);
            
            PositionEvent exitEvent = PositionEvent.builder()
                    .eventType("FORCE_EXIT")
                    .eventTime(Instant.now())
                    .price(position.getCurrentMarketPrice())
                    .profitGP(position.getCurrentProfitGP())
                    .profitPercent(position.getCurrentProfitPercent())
                    .message("Force exit: " + reason)
                    .build();
            
            position.getEvents().add(exitEvent);
            
            activePositions.remove(itemId);
            log.info("Force exited position: {}", position.getItemName());
        }
    }
    
    /**
     * Get all active positions
     */
    public List<FlipPosition> getActivePositions() {
        return new ArrayList<>(activePositions.values());
    }
    
    /**
     * Get position by item ID
     */
    public FlipPosition getPosition(int itemId) {
        return activePositions.get(itemId);
    }
    
    /**
     * Remove position from tracking
     */
    public void removePosition(int itemId) {
        FlipPosition removed = activePositions.remove(itemId);
        if (removed != null) {
            log.info("Removed position from tracking: {}", removed.getItemName());
        }
    }
    
    /**
     * Get count of active positions
     */
    public int getActivePositionCount() {
        return activePositions.size();
    }
    
    // Private helper methods
    
    private void triggerStopLoss(FlipPosition position) {
        if (!position.isStopLossTriggered()) {
            position.setStopLossTriggered(true);
            
            PositionEvent stopLossEvent = PositionEvent.builder()
                    .eventType("STOP_LOSS")
                    .eventTime(Instant.now())
                    .price(position.getCurrentMarketPrice())
                    .profitGP(position.getCurrentProfitGP())
                    .profitPercent(position.getCurrentProfitPercent())
                    .message(String.format("⚠️ STOP-LOSS TRIGGERED at %,d gp (%.1f%% loss)",
                            position.getCurrentMarketPrice(), 
                            Math.abs(position.getCurrentProfitPercent())))
                    .build();
            
            position.getEvents().add(stopLossEvent);
            position.setHealth(PositionHealth.CRITICAL);
            
            log.warn("STOP-LOSS triggered for {}: price {} <= stop-loss {}", 
                    position.getItemName(), 
                    position.getCurrentMarketPrice(), 
                    position.getStopLossPrice());
        }
    }
    
    private void triggerTakeProfit(FlipPosition position) {
        if (!position.isTakeProfitTriggered()) {
            position.setTakeProfitTriggered(true);
            
            PositionEvent takeProfitEvent = PositionEvent.builder()
                    .eventType("TAKE_PROFIT")
                    .eventTime(Instant.now())
                    .price(position.getCurrentMarketPrice())
                    .profitGP(position.getCurrentProfitGP())
                    .profitPercent(position.getCurrentProfitPercent())
                    .message(String.format("🎯 TAKE-PROFIT reached at %,d gp (%.1f%% profit)",
                            position.getCurrentMarketPrice(), 
                            position.getCurrentProfitPercent()))
                    .build();
            
            position.getEvents().add(takeProfitEvent);
            
            log.info("TAKE-PROFIT triggered for {}: price {} >= target {}", 
                    position.getItemName(), 
                    position.getCurrentMarketPrice(), 
                    position.getTakeProfitPrice());
        }
    }
    
    private void triggerTimeExit(FlipPosition position) {
        PositionEvent timeExitEvent = PositionEvent.builder()
                .eventType("TIME_EXIT")
                .eventTime(Instant.now())
                .price(position.getCurrentMarketPrice())
                .profitGP(position.getCurrentProfitGP())
                .profitPercent(position.getCurrentProfitPercent())
                .message(String.format("⏰ Time limit exceeded (%d hours), exit recommended",
                        MAX_HOLD_DURATION_HOURS))
                .build();
        
        position.getEvents().add(timeExitEvent);
        position.setHealth(PositionHealth.MONITOR);
        
        log.info("Time limit exceeded for {}: held for >{}h", 
                position.getItemName(), MAX_HOLD_DURATION_HOURS);
    }
    
    private String determineExitReason(FlipPosition position) {
        if (position.isStopLossTriggered()) {
            return String.format("⚠️ STOP-LOSS TRIGGERED at %,d gp. Exit NOW to limit loss to %.1f%%",
                    position.getStopLossPrice(), 
                    Math.abs(position.getCurrentProfitPercent()));
        }
        
        if (position.isTakeProfitTriggered()) {
            return String.format("🎯 TAKE-PROFIT TARGET REACHED at %,d gp. Profit: %.1f%% (%,d gp)",
                    position.getTakeProfitPrice(),
                    position.getCurrentProfitPercent(),
                    (long)position.getCurrentProfitGP());
        }
        
        long hoursSinceEntry = (Instant.now().getEpochSecond() - 
                                position.getPositionOpenedAt().getEpochSecond()) / 3600;
        if (hoursSinceEntry >= MAX_HOLD_DURATION_HOURS) {
            return String.format("⏰ Time limit exceeded (%dh). Exit to free up capital.", hoursSinceEntry);
        }
        
        if (position.getHealth() == PositionHealth.CRITICAL) {
            return "⚠️ Position health CRITICAL - market conditions deteriorating. Exit recommended.";
        }
        
        return "Exit signal triggered - conditions no longer favorable.";
    }
}

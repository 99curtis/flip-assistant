package com.example.service;

import com.example.model.FlipPosition;
import com.example.model.enums.RiskProfile;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Manages capital allocation, position sizing, and risk controls
 * Ensures intelligent capital distribution and prevents over-exposure
 */
@Slf4j
@Singleton
public class CapitalManagementService {
    
    private final PositionManagerService positionManager;
    
    // Capital tracking
    private final AtomicLong totalCapital = new AtomicLong(0);
    private final AtomicLong startingCapital = new AtomicLong(0);
    
    // Daily loss tracking
    private LocalDate currentTrackingDay;
    private final AtomicLong dailyProfitLoss = new AtomicLong(0);
    private final AtomicLong startOfDayCapital = new AtomicLong(0);
    
    // Risk profile configuration
    private RiskProfile currentRiskProfile = RiskProfile.MODERATE;
    
    // Per-item exposure tracking
    private final Map<Integer, Long> itemExposure = new ConcurrentHashMap<>();
    
    // Capital allocation limits per risk profile
    private static final double CONSERVATIVE_MAX_PER_TRADE = 0.10; // 10% max per trade
    private static final double MODERATE_MAX_PER_TRADE = 0.20;      // 20% max per trade
    private static final double AGGRESSIVE_MAX_PER_TRADE = 0.30;    // 30% max per trade
    
    private static final double CONSERVATIVE_MAX_INVESTED = 0.50;   // 50% max invested
    private static final double MODERATE_MAX_INVESTED = 0.75;       // 75% max invested
    private static final double AGGRESSIVE_MAX_INVESTED = 0.90;     // 90% max invested
    
    // Daily loss limits per risk profile
    private static final double CONSERVATIVE_DAILY_LOSS_LIMIT = 0.05;  // 5% max daily loss
    private static final double MODERATE_DAILY_LOSS_LIMIT = 0.10;      // 10% max daily loss
    private static final double AGGRESSIVE_DAILY_LOSS_LIMIT = 0.15;    // 15% max daily loss
    
    // Diversification limits
    private static final double MAX_SINGLE_ITEM_EXPOSURE = 0.25;  // 25% max in one item
    private static final int MAX_POSITIONS_CONSERVATIVE = 5;
    private static final int MAX_POSITIONS_MODERATE = 10;
    private static final int MAX_POSITIONS_AGGRESSIVE = 15;
    
    @Inject
    public CapitalManagementService(PositionManagerService positionManager) {
        this.positionManager = positionManager;
        this.currentTrackingDay = LocalDate.now();
    }
    
    /**
     * Initialize capital management with starting capital
     */
    public void initialize(long initialCapital) {
        totalCapital.set(initialCapital);
        startingCapital.set(initialCapital);
        startOfDayCapital.set(initialCapital);
        currentTrackingDay = LocalDate.now();
        
        log.info("Capital management initialized with {} gp", initialCapital);
    }
    
    /**
     * Set the risk profile
     */
    public void setRiskProfile(RiskProfile profile) {
        RiskProfile oldProfile = this.currentRiskProfile;
        this.currentRiskProfile = profile;
        
        log.info("Risk profile changed: {} → {}", oldProfile, profile);
    }
    
    /**
     * Get current risk profile
     */
    public RiskProfile getRiskProfile() {
        return currentRiskProfile;
    }
    
    /**
     * Calculate available capital for new positions
     */
    public long getAvailableCapital() {
        updateCapitalTracking();
        
        long invested = getInvestedCapital();
        long maxInvestable = (long)(totalCapital.get() * getMaxInvestedPercent());
        long available = maxInvestable - invested;
        
        return Math.max(0, available);
    }
    
    /**
     * Get total invested capital across all positions
     */
    public long getInvestedCapital() {
        List<FlipPosition> positions = positionManager.getActivePositions();
        
        return positions.stream()
                .mapToLong(p -> p.getBuyPrice() * p.getQuantity())
                .sum();
    }
    
    /**
     * Get total portfolio value (invested + available)
     */
    public long getTotalPortfolioValue() {
        List<FlipPosition> positions = positionManager.getActivePositions();
        
        long currentPositionValue = positions.stream()
                .mapToLong(p -> p.getCurrentMarketPrice() * p.getQuantity())
                .sum();
        
        long available = totalCapital.get() - getInvestedCapital();
        
        return currentPositionValue + available;
    }
    
    /**
     * Calculate recommended position size for an item
     */
    public PositionSizeRecommendation calculatePositionSize(int itemId, long itemPrice, 
                                                            double itemVolatility, 
                                                            long availableCapital) {
        // Get max capital per trade based on risk profile
        double maxPerTradePercent = getMaxPerTradePercent();
        long maxCapitalForTrade = (long)(totalCapital.get() * maxPerTradePercent);
        
        // Adjust for volatility - reduce position size for volatile items
        double volatilityAdjustment = 1.0;
        if (itemVolatility > 0.15) {
            volatilityAdjustment = 0.5; // 50% size for high volatility
        } else if (itemVolatility > 0.10) {
            volatilityAdjustment = 0.75; // 75% size for medium volatility
        }
        
        long adjustedMaxCapital = (long)(maxCapitalForTrade * volatilityAdjustment);
        
        // Don't exceed available capital
        long recommendedCapital = Math.min(adjustedMaxCapital, availableCapital);
        
        // Calculate quantity
        int quantity = itemPrice > 0 ? (int)(recommendedCapital / itemPrice) : 0;
        
        // Check if we should reduce due to existing exposure
        long existingExposure = itemExposure.getOrDefault(itemId, 0L);
        long maxItemExposure = (long)(totalCapital.get() * MAX_SINGLE_ITEM_EXPOSURE);
        long remainingItemCapacity = maxItemExposure - existingExposure;
        
        if (remainingItemCapacity < recommendedCapital) {
            recommendedCapital = Math.max(0, remainingItemCapacity);
            quantity = itemPrice > 0 ? (int)(recommendedCapital / itemPrice) : 0;
        }
        
        // Check position count limit
        boolean withinPositionLimit = canOpenNewPosition();
        
        return new PositionSizeRecommendation(
                quantity,
                recommendedCapital,
                withinPositionLimit,
                volatilityAdjustment,
                existingExposure,
                maxItemExposure
        );
    }
    
    /**
     * Check if a new position can be opened
     */
    public boolean canOpenNewPosition() {
        int currentPositions = positionManager.getActivePositions().size();
        int maxPositions = getMaxPositions();
        
        return currentPositions < maxPositions;
    }
    
    /**
     * Check if daily loss limit has been reached
     */
    public boolean isDailyLossLimitReached() {
        checkAndResetDailyTracking();
        
        double dailyLossPercent = getDailyProfitLossPercent();
        double lossLimit = getDailyLossLimit();
        
        return dailyLossPercent < -lossLimit;
    }
    
    /**
     * Record a position opening
     */
    public void recordPositionOpened(FlipPosition position) {
        long capital = position.getBuyPrice() * position.getQuantity();
        
        // Update item exposure
        itemExposure.merge(position.getItemId(), capital, Long::sum);
        
        log.info("Position opened: {} (Capital: {} gp, Total invested: {} gp)", 
                position.getItemName(), capital, getInvestedCapital());
    }
    
    /**
     * Record a position closing
     */
    public void recordPositionClosed(FlipPosition position) {
        long investedCapital = position.getBuyPrice() * position.getQuantity();
        long returnedCapital = position.getCurrentMarketPrice() * position.getQuantity();
        long profitLoss = returnedCapital - investedCapital;
        
        // Update item exposure
        itemExposure.merge(position.getItemId(), -investedCapital, Long::sum);
        if (itemExposure.get(position.getItemId()) <= 0) {
            itemExposure.remove(position.getItemId());
        }
        
        // Update total capital
        totalCapital.addAndGet(profitLoss);
        
        // Update daily P&L
        dailyProfitLoss.addAndGet(profitLoss);
        
        log.info("Position closed: {} (P&L: {} gp, Total capital: {} gp)", 
                position.getItemName(), profitLoss, totalCapital.get());
    }
    
    /**
     * Get daily profit/loss percentage
     */
    public double getDailyProfitLossPercent() {
        checkAndResetDailyTracking();
        
        long startCapital = startOfDayCapital.get();
        if (startCapital == 0) {
            return 0.0;
        }
        
        return (dailyProfitLoss.get() * 100.0) / startCapital;
    }
    
    /**
     * Get total profit/loss since start
     */
    public long getTotalProfitLoss() {
        return totalCapital.get() - startingCapital.get();
    }
    
    /**
     * Get total profit/loss percentage since start
     */
    public double getTotalProfitLossPercent() {
        long starting = startingCapital.get();
        if (starting == 0) {
            return 0.0;
        }
        
        return (getTotalProfitLoss() * 100.0) / starting;
    }
    
    /**
     * Get capital allocation breakdown
     */
    public CapitalBreakdown getCapitalBreakdown() {
        updateCapitalTracking();
        
        long total = totalCapital.get();
        long invested = getInvestedCapital();
        long available = total - invested;
        long portfolioValue = getTotalPortfolioValue();
        long unrealizedPL = portfolioValue - total;
        
        return new CapitalBreakdown(
                total,
                invested,
                available,
                portfolioValue,
                unrealizedPL,
                getTotalProfitLoss(),
                getDailyProfitLossPercent()
        );
    }
    
    /**
     * Check if position passes risk checks
     */
    public RiskCheckResult performRiskCheck(int itemId, long capitalRequired, double itemVolatility) {
        StringBuilder warnings = new StringBuilder();
        boolean approved = true;
        
        // Check 1: Available capital
        long available = getAvailableCapital();
        if (capitalRequired > available) {
            warnings.append("Insufficient capital. Required: ").append(capitalRequired)
                   .append(" gp, Available: ").append(available).append(" gp. ");
            approved = false;
        }
        
        // Check 2: Daily loss limit
        if (isDailyLossLimitReached()) {
            warnings.append("Daily loss limit reached (")
                   .append(String.format("%.1f%%", Math.abs(getDailyProfitLossPercent())))
                   .append("). Trading halted for today. ");
            approved = false;
        }
        
        // Check 3: Position count limit
        if (!canOpenNewPosition()) {
            warnings.append("Maximum position count reached (")
                   .append(getMaxPositions()).append("). ");
            approved = false;
        }
        
        // Check 4: Item exposure limit
        long existingExposure = itemExposure.getOrDefault(itemId, 0L);
        long maxItemExposure = (long)(totalCapital.get() * MAX_SINGLE_ITEM_EXPOSURE);
        if (existingExposure + capitalRequired > maxItemExposure) {
            warnings.append("Item exposure limit exceeded. Max: ")
                   .append(maxItemExposure).append(" gp per item. ");
            approved = false;
        }
        
        // Check 5: High volatility warning (not blocking)
        if (itemVolatility > 0.15) {
            warnings.append("⚠️ High volatility item (")
                   .append(String.format("%.1f%%", itemVolatility * 100))
                   .append("). Consider reducing position size. ");
        }
        
        return new RiskCheckResult(approved, warnings.toString());
    }
    
    // Helper methods
    
    private void updateCapitalTracking() {
        // Recalculate total capital based on positions
        List<FlipPosition> positions = positionManager.getActivePositions();
        
        long investedCost = positions.stream()
                .mapToLong(p -> p.getBuyPrice() * p.getQuantity())
                .sum();
        
        long currentValue = positions.stream()
                .mapToLong(p -> p.getCurrentMarketPrice() * p.getQuantity())
                .sum();
        
        long unrealizedPL = currentValue - investedCost;
        
        // Log unrealized P&L for tracking
        log.debug("Capital update: invested={}, current value={}, unrealized P&L={}", 
                investedCost, currentValue, unrealizedPL);
        
        // Total capital = starting capital + realized P&L + unrealized P&L
        // (This is simplified - in production would track realized gains separately)
    }
    
    private void checkAndResetDailyTracking() {
        LocalDate today = LocalDate.now();
        
        if (!today.equals(currentTrackingDay)) {
            // New day - reset daily tracking
            log.info("New trading day. Resetting daily P&L tracking. Previous day P&L: {} gp ({}%)",
                    dailyProfitLoss.get(), getDailyProfitLossPercent());
            
            dailyProfitLoss.set(0);
            startOfDayCapital.set(totalCapital.get());
            currentTrackingDay = today;
        }
    }
    
    private double getMaxPerTradePercent() {
        switch (currentRiskProfile) {
            case CONSERVATIVE:
                return CONSERVATIVE_MAX_PER_TRADE;
            case AGGRESSIVE:
                return AGGRESSIVE_MAX_PER_TRADE;
            case MODERATE:
            default:
                return MODERATE_MAX_PER_TRADE;
        }
    }
    
    private double getMaxInvestedPercent() {
        switch (currentRiskProfile) {
            case CONSERVATIVE:
                return CONSERVATIVE_MAX_INVESTED;
            case AGGRESSIVE:
                return AGGRESSIVE_MAX_INVESTED;
            case MODERATE:
            default:
                return MODERATE_MAX_INVESTED;
        }
    }
    
    private double getDailyLossLimit() {
        switch (currentRiskProfile) {
            case CONSERVATIVE:
                return CONSERVATIVE_DAILY_LOSS_LIMIT;
            case AGGRESSIVE:
                return AGGRESSIVE_DAILY_LOSS_LIMIT;
            case MODERATE:
            default:
                return MODERATE_DAILY_LOSS_LIMIT;
        }
    }
    
    private int getMaxPositions() {
        switch (currentRiskProfile) {
            case CONSERVATIVE:
                return MAX_POSITIONS_CONSERVATIVE;
            case AGGRESSIVE:
                return MAX_POSITIONS_AGGRESSIVE;
            case MODERATE:
            default:
                return MAX_POSITIONS_MODERATE;
        }
    }
    
    /**
     * Reset capital management (for testing)
     */
    public void reset() {
        totalCapital.set(0);
        startingCapital.set(0);
        startOfDayCapital.set(0);
        dailyProfitLoss.set(0);
        itemExposure.clear();
        currentTrackingDay = LocalDate.now();
        log.info("CapitalManagementService reset");
    }
    
    // Data classes
    
    public static class PositionSizeRecommendation {
        public final int recommendedQuantity;
        public final long recommendedCapital;
        public final boolean withinPositionLimit;
        public final double volatilityAdjustment;
        public final long existingItemExposure;
        public final long maxItemExposure;
        
        public PositionSizeRecommendation(int quantity, long capital, boolean withinLimit,
                                         double volatilityAdj, long existingExposure, long maxExposure) {
            this.recommendedQuantity = quantity;
            this.recommendedCapital = capital;
            this.withinPositionLimit = withinLimit;
            this.volatilityAdjustment = volatilityAdj;
            this.existingItemExposure = existingExposure;
            this.maxItemExposure = maxExposure;
        }
    }
    
    public static class CapitalBreakdown {
        public final long totalCapital;
        public final long investedCapital;
        public final long availableCapital;
        public final long portfolioValue;
        public final long unrealizedProfitLoss;
        public final long totalProfitLoss;
        public final double dailyProfitLossPercent;
        
        public CapitalBreakdown(long total, long invested, long available, long portfolioValue,
                               long unrealizedPL, long totalPL, double dailyPLPercent) {
            this.totalCapital = total;
            this.investedCapital = invested;
            this.availableCapital = available;
            this.portfolioValue = portfolioValue;
            this.unrealizedProfitLoss = unrealizedPL;
            this.totalProfitLoss = totalPL;
            this.dailyProfitLossPercent = dailyPLPercent;
        }
    }
    
    public static class RiskCheckResult {
        public final boolean approved;
        public final String warnings;
        
        public RiskCheckResult(boolean approved, String warnings) {
            this.approved = approved;
            this.warnings = warnings;
        }
        
        public boolean hasWarnings() {
            return warnings != null && !warnings.isEmpty();
        }
    }
}

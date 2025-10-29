package com.example.service;

import com.example.model.ItemMarketData;
import com.example.model.MarketMomentum;
import com.example.model.PricePoint;
import com.example.model.TechnicalIndicators;
import com.example.model.enums.*;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.List;

/**
 * Analyzes current market conditions and trends
 */
@Slf4j
@Singleton
public class MarketConditionAnalyzer {
    
    private final TechnicalAnalysisService technicalAnalysisService;
    
    @Inject
    public MarketConditionAnalyzer(TechnicalAnalysisService technicalAnalysisService) {
        this.technicalAnalysisService = technicalAnalysisService;
    }
    
    /**
     * Analyze complete market condition for an item
     */
    public MarketMomentum analyzeMarketCondition(ItemMarketData data) {
        List<PricePoint> history = data.getPriceHistory();
        
        if (history == null || history.isEmpty()) {
            return createNeutralMomentum();
        }
        
        TrendStrength strength = calculateTrendStrength(history);
        double momentum = technicalAnalysisService.calculateMomentum(history);
        double acceleration = calculateAcceleration(history);
        VolumePattern volumePattern = evaluateVolumePattern(history);
        MarketPhase phase = detectMarketPhase(history);
        double volatility = calculateVolatility(history);
        boolean reversalLikely = detectReversal(history);
        
        return MarketMomentum.builder()
                .strength(strength)
                .momentum(momentum)
                .acceleration(acceleration)
                .volumePattern(volumePattern)
                .phase(phase)
                .volatility(volatility)
                .reversalLikely(reversalLikely)
                .lastUpdated(Instant.now())
                .build();
    }
    
    /**
     * Calculate trend strength from price history
     */
    public TrendStrength calculateTrendStrength(List<PricePoint> history) {
        double momentum = technicalAnalysisService.calculateMomentum(history);
        
        if (momentum >= 15.0) {
            return TrendStrength.VERY_STRONG_UP;
        } else if (momentum >= 8.0) {
            return TrendStrength.STRONG_UP;
        } else if (momentum >= 3.0) {
            return TrendStrength.MODERATE_UP;
        } else if (momentum <= -15.0) {
            return TrendStrength.VERY_STRONG_DOWN;
        } else if (momentum <= -8.0) {
            return TrendStrength.STRONG_DOWN;
        } else if (momentum <= -3.0) {
            return TrendStrength.MODERATE_DOWN;
        } else {
            return TrendStrength.NEUTRAL;
        }
    }
    
    /**
     * Calculate momentum acceleration (rate of change)
     */
    public double calculateAcceleration(List<PricePoint> history) {
        if (history == null || history.size() < 20) {
            return 0.0;
        }
        
        int size = history.size();
        int quarterSize = size / 4;
        
        // Recent momentum
        List<PricePoint> recent = history.subList(size - quarterSize, size);
        double recentMomentum = technicalAnalysisService.calculateMomentum(recent);
        
        // Older momentum
        List<PricePoint> older = history.subList(size - (quarterSize * 2), size - quarterSize);
        double olderMomentum = technicalAnalysisService.calculateMomentum(older);
        
        return recentMomentum - olderMomentum;
    }
    
    /**
     * Evaluate volume pattern
     */
    public VolumePattern evaluateVolumePattern(List<PricePoint> history) {
        double volumeTrend = technicalAnalysisService.calculateVolumeTrend(history);
        double volatility = calculateVolumeVolatility(history);
        
        if (volatility > 0.3) {
            return VolumePattern.VOLATILE;
        } else if (volumeTrend > 20.0) {
            return VolumePattern.INCREASING;
        } else if (volumeTrend < -20.0) {
            return VolumePattern.DECREASING;
        } else {
            return VolumePattern.STABLE;
        }
    }
    
    /**
     * Detect current market phase
     */
    public MarketPhase detectMarketPhase(List<PricePoint> history) {
        if (history == null || history.size() < 20) {
            return MarketPhase.ACCUMULATION;
        }
        
        double momentum = technicalAnalysisService.calculateMomentum(history);
        double volumeTrend = technicalAnalysisService.calculateVolumeTrend(history);
        
        // Markup: Strong upward price movement with increasing volume
        if (momentum > 8.0 && volumeTrend > 15.0) {
            return MarketPhase.MARKUP;
        }
        
        // Markdown: Strong downward price movement
        if (momentum < -8.0) {
            return MarketPhase.MARKDOWN;
        }
        
        // Distribution: Topping out, volume increasing but price stalling
        if (momentum > 0 && momentum < 3.0 && volumeTrend > 20.0) {
            return MarketPhase.DISTRIBUTION;
        }
        
        // Accumulation: Stable/slight upward with stable volume
        return MarketPhase.ACCUMULATION;
    }
    
    /**
     * Calculate price volatility
     */
    public double calculateVolatility(List<PricePoint> history) {
        if (history == null || history.size() < 2) {
            return 0.0;
        }
        
        // Calculate average price
        double sum = 0.0;
        for (PricePoint point : history) {
            sum += point.getBuyPrice();
        }
        double average = sum / history.size();
        
        // Calculate standard deviation
        double varianceSum = 0.0;
        for (PricePoint point : history) {
            double diff = point.getBuyPrice() - average;
            varianceSum += diff * diff;
        }
        
        double variance = varianceSum / history.size();
        double stdDev = Math.sqrt(variance);
        
        // Return volatility as percentage of average
        return (stdDev / average);
    }
    
    /**
     * Calculate volume volatility
     */
    private double calculateVolumeVolatility(List<PricePoint> history) {
        if (history == null || history.size() < 2) {
            return 0.0;
        }
        
        double sum = 0.0;
        for (PricePoint point : history) {
            sum += point.getVolume();
        }
        double average = sum / history.size();
        
        if (average == 0) {
            return 0.0;
        }
        
        double varianceSum = 0.0;
        for (PricePoint point : history) {
            double diff = point.getVolume() - average;
            varianceSum += diff * diff;
        }
        
        double variance = varianceSum / history.size();
        double stdDev = Math.sqrt(variance);
        
        return (stdDev / average);
    }
    
    /**
     * Detect if a trend reversal is likely
     */
    public boolean detectReversal(List<PricePoint> history) {
        if (history == null || history.size() < 10) {
            return false;
        }
        
        TechnicalIndicators indicators = technicalAnalysisService.calculateIndicators(
                ItemMarketData.builder()
                        .priceHistory(history)
                        .build()
        );
        
        double rsi = indicators.getRsi();
        double momentum = indicators.getMomentum();
        
        // Overbought condition (potential bearish reversal)
        if (rsi > 70 && momentum > 0) {
            return true;
        }
        
        // Oversold condition (potential bullish reversal)
        if (rsi < 30 && momentum < 0) {
            return true;
        }
        
        // Check for momentum divergence
        double acceleration = calculateAcceleration(history);
        if (Math.abs(acceleration) > 5.0) {
            return true;
        }
        
        return false;
    }
    
    /**
     * Check if trend is strong
     */
    public boolean isTrendStrong(MarketMomentum momentum) {
        return momentum.getStrength() == TrendStrength.STRONG_UP ||
               momentum.getStrength() == TrendStrength.VERY_STRONG_UP ||
               momentum.getStrength() == TrendStrength.STRONG_DOWN ||
               momentum.getStrength() == TrendStrength.VERY_STRONG_DOWN;
    }
    
    /**
     * Check if current conditions are good for entry
     */
    public boolean isGoodEntryPoint(ItemMarketData data) {
        // Use pre-calculated momentum from ItemMarketData if available
        MarketMomentum momentum = data.getMomentum();
        
        // If no momentum data, analyze from price history
        if (momentum == null) {
            momentum = analyzeMarketCondition(data);
        }
        
        // Must have bullish momentum
        if (momentum.getMomentum() <= 0) {
            return false;
        }
        
        // Volume should be increasing or stable (not decreasing)
        if (momentum.getVolumePattern() == VolumePattern.DECREASING) {
            return false;
        }
        
        // Not in distribution or markdown phase
        if (momentum.getPhase() == MarketPhase.DISTRIBUTION ||
            momentum.getPhase() == MarketPhase.MARKDOWN) {
            return false;
        }
        
        // Reversal not imminent
        if (momentum.isReversalLikely()) {
            return false;
        }
        
        return true;
    }
    
    /**
     * Check if current conditions are good for exit
     */
    public boolean isGoodExitPoint(ItemMarketData data) {
        MarketMomentum momentum = analyzeMarketCondition(data);
        
        // Weakening momentum
        if (Math.abs(momentum.getAcceleration()) < -2.0) {
            return true;
        }
        
        // Reversal likely
        if (momentum.isReversalLikely()) {
            return true;
        }
        
        // Entering distribution or markdown phase
        if (momentum.getPhase() == MarketPhase.DISTRIBUTION ||
            momentum.getPhase() == MarketPhase.MARKDOWN) {
            return true;
        }
        
        return false;
    }
    
    private MarketMomentum createNeutralMomentum() {
        return MarketMomentum.builder()
                .strength(TrendStrength.NEUTRAL)
                .momentum(0.0)
                .acceleration(0.0)
                .volumePattern(VolumePattern.STABLE)
                .phase(MarketPhase.ACCUMULATION)
                .volatility(0.0)
                .reversalLikely(false)
                .lastUpdated(Instant.now())
                .build();
    }
}

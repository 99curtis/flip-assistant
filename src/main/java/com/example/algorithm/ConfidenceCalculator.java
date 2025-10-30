package com.example.algorithm;

import com.example.model.ItemMarketData;
import com.example.model.MarketMomentum;
import com.example.model.TechnicalIndicators;
import com.example.model.enums.MarketPhase;
import com.example.model.enums.TrendDirection;
import com.example.model.enums.VolumePattern;
import com.example.service.TechnicalAnalysisService;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Calculates confidence scores for trading signals
 */
@Slf4j
@Singleton
public class ConfidenceCalculator {
    
    private final TechnicalAnalysisService technicalAnalysisService;
    
    @Inject
    public ConfidenceCalculator(TechnicalAnalysisService technicalAnalysisService) {
        this.technicalAnalysisService = technicalAnalysisService;
    }
    
    /**
     * Calculate overall confidence score (0-100)
     * Updated weights to prioritize trading activity and recency for quick flips
     */
    public double calculateConfidence(ItemMarketData data, MarketMomentum momentum) {
        double confidence = 0.0;
        double maxPoints = 100.0;
        
        // Volume & Recency (35 points) - INCREASED: Critical for quick flips
        confidence += evaluateVolumeAndRecency(data, momentum);
        
        // Momentum Analysis (25 points) - MAINTAINED: Still important
        confidence += evaluateMomentum(momentum);
        
        // Technical Indicators (20 points) - DECREASED: Less critical for quick flips
        confidence += evaluateTechnicalIndicators(data);
        
        // Price Action (15 points) - MAINTAINED
        confidence += evaluatePriceAction(data, momentum);
        
        // Liquidity (5 points) - NEW: Bonus for high liquidity
        confidence += evaluateLiquidity(data);
        
        // Apply deductions for risk factors
        confidence -= evaluateRiskDeductions(data, momentum);
        
        // Clamp between 0 and 100
        return Math.max(0.0, Math.min(confidence, maxPoints));
    }
    
    /**
     * Evaluate volume patterns and trading recency (max 35 points)
     * Higher score for recently traded items with strong volume
     */
    private double evaluateVolumeAndRecency(ItemMarketData data, MarketMomentum momentum) {
        double points = 0.0;
        
        // Trading Recency (20 points)
        long now = System.currentTimeMillis();
        long lastBuyTime = data.getLastBuyTime() != null ? data.getLastBuyTime().toEpochMilli() : 0;
        long lastSellTime = data.getLastSellTime() != null ? data.getLastSellTime().toEpochMilli() : 0;
        long mostRecent = Math.max(lastBuyTime, lastSellTime);
        
        if (mostRecent > 0) {
            long timeSinceLastTrade = now - mostRecent;
            long minutes = timeSinceLastTrade / (1000 * 60);
            
            if (minutes < 5) {
                points += 20; // Very recently traded - excellent
            } else if (minutes < 15) {
                points += 16; // Recently traded - very good
            } else if (minutes < 30) {
                points += 12; // Moderately recent - good
            } else if (minutes < 60) {
                points += 8; // Getting stale - okay
            } else if (minutes < 120) {
                points += 4; // Stale - marginal
            }
            // No points if > 2 hours
        }
        
        // Volume Pattern (15 points)
        if (momentum.getVolumePattern() == VolumePattern.INCREASING) {
            points += 15; // Volume confirming trend - excellent
        } else if (momentum.getVolumePattern() == VolumePattern.STABLE) {
            points += 10; // Stable volume - good
        } else if (momentum.getVolumePattern() == VolumePattern.DECREASING) {
            points += 5; // Decreasing volume - marginal
        }
        
        return points;
    }
    
    /**
     * Evaluate liquidity for quick execution (max 5 points)
     */
    private double evaluateLiquidity(ItemMarketData data) {
        double points = 0.0;
        
        // High volume relative to GE limit = easier to trade
        if (data.getVolume() > 0 && data.getGeLimit() > 0) {
            double volumeRatio = (double) data.getVolume() / data.getGeLimit();
            
            if (volumeRatio >= 50) {
                points += 5; // Extremely liquid
            } else if (volumeRatio >= 20) {
                points += 4; // Very liquid
            } else if (volumeRatio >= 10) {
                points += 3; // Liquid
            } else if (volumeRatio >= 5) {
                points += 2; // Moderately liquid
            } else if (volumeRatio >= 2) {
                points += 1; // Marginally liquid
            }
        }
        
        return points;
    }
    
    /**
     * Evaluate technical indicators (max 20 points)
     * Reduced weight for quick flip focus
     */
    private double evaluateTechnicalIndicators(ItemMarketData data) {
        double points = 0.0;
        
        TechnicalIndicators indicators = technicalAnalysisService.calculateIndicators(data);
        
        // RSI Analysis (6 points)
        double rsi = indicators.getRsi();
        if (rsi >= 30 && rsi <= 70) {
            points += 6; // Not overbought/oversold
        }
        if (rsi >= 30 && rsi <= 50) {
            points += 3; // Good range for buy signal
        }
        
        // MACD Crossover (8 points)
        if (indicators.getMacd() > indicators.getMacdSignal()) {
            points += 8; // Bullish crossover
        }
        
        // Price vs Moving Averages (6 points)
        if (data.getLastBuyPrice() > indicators.getSma()) {
            points += 3; // Price above SMA
        }
        if (data.getLastBuyPrice() > indicators.getEma12()) {
            points += 3; // Price above short-term EMA
        }
        
        return points;
    }
    
    /**
     * Evaluate momentum strength (max 25 points)
     */
    private double evaluateMomentum(MarketMomentum momentum) {
        double points = 0.0;
        
        // Momentum Strength (15 points)
        double momentumValue = Math.abs(momentum.getMomentum());
        if (momentumValue > 15.0) {
            points += 15; // Very strong momentum
        } else if (momentumValue > 8.0) {
            points += 10; // Strong momentum
        } else if (momentumValue > 3.0) {
            points += 5; // Moderate momentum
        }
        
        // Momentum Acceleration (10 points)
        if (momentum.isReversalLikely()) {
            points -= 10; // Momentum weakening
        } else if (Math.abs(momentum.getAcceleration()) > 3.0) {
            points += 10; // Strong acceleration
        } else if (Math.abs(momentum.getAcceleration()) > 1.0) {
            points += 5; // Moderate acceleration
        }
        
        return points;
    }
    
    /**
     * Evaluate price action patterns (max 15 points)
     */
    private double evaluatePriceAction(ItemMarketData data, MarketMomentum momentum) {
        double points = 0.0;
        
        // Market Phase (10 points)
        if (momentum.getPhase() == MarketPhase.ACCUMULATION || 
            momentum.getPhase() == MarketPhase.MARKUP) {
            points += 10; // Bullish phases
        }
        
        // Trend Consistency (5 points)
        if (data.getShortTermTrend() == TrendDirection.UP &&
            data.getMediumTermTrend() == TrendDirection.UP) {
            points += 5; // Trends aligned
        }
        
        return points;
    }
    
    /**
     * Calculate deductions for risk factors
     * Recency is now critical - heavily penalize stale items
     */
    private double evaluateRiskDeductions(ItemMarketData data, MarketMomentum momentum) {
        double deductions = 0.0;
        
        // Stale trading data - CRITICAL for quick flips
        long now = System.currentTimeMillis();
        long lastBuyTime = data.getLastBuyTime() != null ? data.getLastBuyTime().toEpochMilli() : 0;
        long lastSellTime = data.getLastSellTime() != null ? data.getLastSellTime().toEpochMilli() : 0;
        long mostRecent = Math.max(lastBuyTime, lastSellTime);
        
        if (mostRecent > 0) {
            long timeSinceLastTrade = now - mostRecent;
            long minutes = timeSinceLastTrade / (1000 * 60);
            
            if (minutes > 120) {
                deductions += 25; // Very stale - major penalty
            } else if (minutes > 60) {
                deductions += 15; // Stale - significant penalty
            }
        } else {
            deductions += 30; // No trading data - maximum penalty
        }
        
        // High volatility
        if (momentum.getVolatility() > 0.15) {
            deductions += 8;
        }
        
        // Low liquidity
        if (data.getLiquidity() == null) {
            deductions += 8;
        }
        
        // Conflicting indicators
        if (data.getShortTermTrend() != data.getMediumTermTrend()) {
            deductions += 10;
        }
        
        // Reversal likely
        if (momentum.isReversalLikely()) {
            deductions += 8;
        }
        
        return deductions;
    }
    
    /**
     * Calculate confidence for a specific signal type
     */
    public double calculateSignalConfidence(ItemMarketData data, MarketMomentum momentum, 
                                            String signalType) {
        double baseConfidence = calculateConfidence(data, momentum);
        
        // Adjust based on signal type
        if ("BUY".equals(signalType)) {
            // Additional checks for buy signals
            if (momentum.getMomentum() > 0 && 
                momentum.getVolumePattern() == VolumePattern.INCREASING) {
                baseConfidence += 5;
            }
        } else if ("SELL".equals(signalType)) {
            // Additional checks for sell signals
            if (momentum.getPhase() == MarketPhase.DISTRIBUTION) {
                baseConfidence += 5;
            }
        }
        
        return Math.min(baseConfidence, 100.0);
    }
}

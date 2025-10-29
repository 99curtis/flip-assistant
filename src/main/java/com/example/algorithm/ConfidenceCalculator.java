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
     */
    public double calculateConfidence(ItemMarketData data, MarketMomentum momentum) {
        double confidence = 0.0;
        double maxPoints = 100.0;
        
        // Technical Indicators (40 points)
        confidence += evaluateTechnicalIndicators(data);
        
        // Momentum Analysis (25 points)
        confidence += evaluateMomentum(momentum);
        
        // Volume Confirmation (20 points)
        confidence += evaluateVolume(data, momentum);
        
        // Price Action (15 points)
        confidence += evaluatePriceAction(data, momentum);
        
        // Apply deductions for risk factors
        confidence -= evaluateRiskDeductions(data, momentum);
        
        // Clamp between 0 and 100
        return Math.max(0.0, Math.min(confidence, maxPoints));
    }
    
    /**
     * Evaluate technical indicators (max 40 points)
     */
    private double evaluateTechnicalIndicators(ItemMarketData data) {
        double points = 0.0;
        
        TechnicalIndicators indicators = technicalAnalysisService.calculateIndicators(data);
        
        // RSI Analysis (10 points)
        double rsi = indicators.getRsi();
        if (rsi >= 30 && rsi <= 70) {
            points += 10; // Not overbought/oversold
        }
        if (rsi >= 30 && rsi <= 50) {
            points += 5; // Good range for buy signal
        }
        
        // MACD Crossover (15 points)
        if (indicators.getMacd() > indicators.getMacdSignal()) {
            points += 15; // Bullish crossover
        }
        
        // Price vs Moving Averages (10 points)
        if (data.getLastBuyPrice() > indicators.getSma()) {
            points += 5; // Price above SMA
        }
        if (data.getLastBuyPrice() > indicators.getEma12()) {
            points += 5; // Price above short-term EMA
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
     * Evaluate volume patterns (max 20 points)
     */
    private double evaluateVolume(ItemMarketData data, MarketMomentum momentum) {
        double points = 0.0;
        
        // Volume Pattern (10 points)
        if (momentum.getVolumePattern() == VolumePattern.INCREASING) {
            points += 10; // Volume confirming trend
        } else if (momentum.getVolumePattern() == VolumePattern.STABLE) {
            points += 5; // Stable volume
        }
        
        // Volume Spike (10 points)
        if (data.getVolume() > 0) {
            // Calculate if volume is above average
            // For now, use a simplified check
            if (momentum.getVolumePattern() == VolumePattern.INCREASING) {
                points += 10;
            }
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
     */
    private double evaluateRiskDeductions(ItemMarketData data, MarketMomentum momentum) {
        double deductions = 0.0;
        
        // High volatility
        if (momentum.getVolatility() > 0.15) {
            deductions += 10;
        }
        
        // Low liquidity
        if (data.getLiquidity() == null) {
            deductions += 10;
        }
        
        // Conflicting indicators
        if (data.getShortTermTrend() != data.getMediumTermTrend()) {
            deductions += 15;
        }
        
        // Reversal likely
        if (momentum.isReversalLikely()) {
            deductions += 10;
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

package com.example.algorithm;

import com.example.model.ItemMarketData;
import com.example.model.MarketMomentum;
import com.example.model.RiskAssessment;
import com.example.model.RiskFactor;
import com.example.model.enums.RiskLevel;
import com.example.model.enums.VolumeLevel;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/**
 * Calculates risk scores for trading opportunities
 */
@Slf4j
@Singleton
public class RiskCalculator {
    
    /**
     * Calculate comprehensive risk assessment
     */
    public RiskAssessment calculateRiskAssessment(ItemMarketData data, MarketMomentum momentum,
                                                   long recommendedCapital, double expectedProfitPercent) {
        double riskScore = calculateRiskScore(data, momentum);
        List<RiskFactor> factors = identifyRiskFactors(data, momentum);
        long maxRecommendedCapital = calculateMaxCapital(data, riskScore);
        double potentialLoss = calculatePotentialLoss(data, recommendedCapital);
        double potentialGain = (recommendedCapital * expectedProfitPercent) / 100.0;
        double riskRewardRatio = potentialLoss > 0 ? potentialGain / potentialLoss : 0.0;
        RiskLevel confidenceLevel = determineRiskLevel(riskScore);
        String mitigation = generateMitigationStrategy(factors);
        
        return RiskAssessment.builder()
                .riskScore(riskScore)
                .factors(factors)
                .maxRecommendedCapital(maxRecommendedCapital)
                .potentialLoss(potentialLoss)
                .potentialGain(potentialGain)
                .riskRewardRatio(riskRewardRatio)
                .confidenceLevel(confidenceLevel)
                .mitigation(mitigation)
                .build();
    }
    
    /**
     * Calculate overall risk score (0-100, higher = riskier)
     * Updated weights to prioritize liquidity and trading activity for quick flips
     */
    public double calculateRiskScore(ItemMarketData data, MarketMomentum momentum) {
        double risk = 0.0;
        
        // Liquidity (35% weight) - INCREASED: Critical for quick flips
        risk += evaluateLiquidityRisk(data.getLiquidity(), data.getVolume()) * 0.35;
        
        // Volatility (25% weight) - DECREASED: Less critical if item is liquid
        risk += evaluateVolatilityRisk(momentum.getVolatility()) * 0.25;
        
        // Trading Recency (20% weight) - NEW: How recently traded
        risk += evaluateRecencyRisk(data) * 0.20;
        
        // Market Conditions (10% weight) - DECREASED: Less important for quick flips
        risk += evaluateMarketConditionRisk(momentum) * 0.10;
        
        // Capital Requirement (10% weight) - DECREASED: Less important than liquidity
        risk += evaluateCapitalRisk(data.getLastBuyPrice()) * 0.10;
        
        return Math.min(risk, 100.0);
    }
    
    /**
     * Evaluate trading recency risk (0-100)
     * Stale items = higher risk for quick flips
     */
    private double evaluateRecencyRisk(ItemMarketData data) {
        long now = System.currentTimeMillis();
        long lastBuyTime = data.getLastBuyTime() != null ? data.getLastBuyTime().toEpochMilli() : 0;
        long lastSellTime = data.getLastSellTime() != null ? data.getLastSellTime().toEpochMilli() : 0;
        long mostRecent = Math.max(lastBuyTime, lastSellTime);
        
        if (mostRecent == 0) {
            return 100.0; // No recent trading data = very high risk
        }
        
        long timeSinceLastTrade = now - mostRecent;
        long minutes = timeSinceLastTrade / (1000 * 60);
        
        if (minutes < 5) {
            return 5.0; // Very recently traded - excellent
        } else if (minutes < 15) {
            return 15.0; // Recently traded - good
        } else if (minutes < 30) {
            return 30.0; // Moderately recent - okay
        } else if (minutes < 60) {
            return 50.0; // Getting stale - medium risk
        } else if (minutes < 120) {
            return 70.0; // Stale - high risk
        } else {
            return 95.0; // Very stale - very high risk
        }
    }
    
    /**
     * Evaluate volatility risk (0-100)
     */
    private double evaluateVolatilityRisk(double volatility) {
        if (volatility > 0.20) {
            return 100.0; // Very high volatility
        } else if (volatility > 0.15) {
            return 75.0; // High volatility
        } else if (volatility > 0.10) {
            return 50.0; // Medium volatility
        } else if (volatility > 0.05) {
            return 25.0; // Low volatility
        } else {
            return 10.0; // Very low volatility
        }
    }
    
    /**
     * Evaluate liquidity risk (0-100)
     */
    private double evaluateLiquidityRisk(VolumeLevel liquidity, long volume) {
        if (liquidity == null) {
            return 80.0; // Unknown liquidity = high risk
        }
        
        switch (liquidity) {
            case VERY_LOW:
                return 100.0;
            case LOW:
                return 75.0;
            case MEDIUM:
                return 50.0;
            case HIGH:
                return 25.0;
            case VERY_HIGH:
                return 10.0;
            default:
                return 50.0;
        }
    }
    
    /**
     * Evaluate capital requirement risk (0-100)
     */
    private double evaluateCapitalRisk(long itemPrice) {
        if (itemPrice > 10000000) { // > 10M
            return 100.0;
        } else if (itemPrice > 5000000) { // > 5M
            return 75.0;
        } else if (itemPrice > 1000000) { // > 1M
            return 50.0;
        } else if (itemPrice > 100000) { // > 100K
            return 25.0;
        } else {
            return 10.0;
        }
    }
    
    /**
     * Evaluate market condition risk (0-100)
     */
    private double evaluateMarketConditionRisk(MarketMomentum momentum) {
        double risk = 0.0;
        
        // Weak or neutral trends are riskier
        switch (momentum.getStrength()) {
            case NEUTRAL:
                risk += 60.0;
                break;
            case MODERATE_UP:
            case MODERATE_DOWN:
                risk += 40.0;
                break;
            case STRONG_UP:
            case STRONG_DOWN:
                risk += 20.0;
                break;
            case VERY_STRONG_UP:
            case VERY_STRONG_DOWN:
                risk += 10.0;
                break;
        }
        
        // Reversal likely = higher risk
        if (momentum.isReversalLikely()) {
            risk += 30.0;
        }
        
        return Math.min(risk, 100.0);
    }
    
    /**
     * Identify specific risk factors
     */
    private List<RiskFactor> identifyRiskFactors(ItemMarketData data, MarketMomentum momentum) {
        List<RiskFactor> factors = new ArrayList<>();
        
        // Volatility risk
        if (momentum.getVolatility() > 0.15) {
            factors.add(RiskFactor.builder()
                    .name("High Volatility")
                    .description("Price swings are large and unpredictable")
                    .impactScore(momentum.getVolatility() * 100)
                    .mitigation("Use tighter stop-losses and smaller position sizes")
                    .build());
        }
        
        // Liquidity risk
        if (data.getLiquidity() == VolumeLevel.LOW || 
            data.getLiquidity() == VolumeLevel.VERY_LOW) {
            factors.add(RiskFactor.builder()
                    .name("Low Liquidity")
                    .description("Difficult to exit position quickly")
                    .impactScore(75.0)
                    .mitigation("Plan exit strategy in advance, avoid large positions")
                    .build());
        }
        
        // Capital concentration risk
        if (data.getLastBuyPrice() > 1000000) {
            factors.add(RiskFactor.builder()
                    .name("High Capital Requirement")
                    .description("Significant portion of capital in single item")
                    .impactScore(50.0)
                    .mitigation("Reduce position size, diversify across items")
                    .build());
        }
        
        // Reversal risk
        if (momentum.isReversalLikely()) {
            factors.add(RiskFactor.builder()
                    .name("Potential Reversal")
                    .description("Trend may reverse soon")
                    .impactScore(60.0)
                    .mitigation("Consider shorter hold time, tighter profit targets")
                    .build());
        }
        
        // Weak trend risk
        if (momentum.getMomentum() < 5.0 && momentum.getMomentum() > -5.0) {
            factors.add(RiskFactor.builder()
                    .name("Weak Trend")
                    .description("No clear directional momentum")
                    .impactScore(40.0)
                    .mitigation("Wait for stronger confirmation before entering")
                    .build());
        }
        
        return factors;
    }
    
    /**
     * Calculate maximum recommended capital based on risk
     */
    private long calculateMaxCapital(ItemMarketData data, double riskScore) {
        // Base recommendation: lower risk = higher allocation
        double allocationPercent;
        
        if (riskScore < 30) {
            allocationPercent = 0.25; // 25% for low risk
        } else if (riskScore < 50) {
            allocationPercent = 0.15; // 15% for medium risk
        } else if (riskScore < 70) {
            allocationPercent = 0.10; // 10% for high risk
        } else {
            allocationPercent = 0.05; // 5% for very high risk
        }
        
        // This would be multiplied by available capital in actual use
        return (long)(1000000 * allocationPercent); // Example with 1M capital
    }
    
    /**
     * Calculate potential loss with default stop-loss
     */
    private double calculatePotentialLoss(ItemMarketData data, long capital) {
        // Assume 7% stop-loss
        return capital * 0.07;
    }
    
    /**
     * Determine risk level category
     */
    private RiskLevel determineRiskLevel(double riskScore) {
        if (riskScore < 30) {
            return RiskLevel.LOW;
        } else if (riskScore < 60) {
            return RiskLevel.MEDIUM;
        } else {
            return RiskLevel.HIGH;
        }
    }
    
    /**
     * Generate mitigation strategy
     */
    private String generateMitigationStrategy(List<RiskFactor> factors) {
        if (factors.isEmpty()) {
            return "No significant risks identified. Follow standard risk management.";
        }
        
        StringBuilder strategy = new StringBuilder();
        strategy.append("Risk mitigation steps: ");
        
        for (int i = 0; i < factors.size(); i++) {
            if (i > 0) {
                strategy.append("; ");
            }
            strategy.append(factors.get(i).getMitigation());
        }
        
        return strategy.toString();
    }
}

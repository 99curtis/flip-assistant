package com.example.service;

import com.example.GETradingAssistantConfig;
import com.example.algorithm.RiskCalculator;
import com.example.model.ItemMarketData;
import com.example.model.TradingRecommendation;
import com.example.model.TradingSignal;
import com.example.model.enums.RiskLevel;
import com.example.model.enums.RiskProfile;
import com.example.model.enums.SignalType;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Ranks and filters trading opportunities based on multiple criteria
 */
@Slf4j
@Singleton
public class RecommendationEngine {
    
    private final TradingSignalService tradingSignalService;
    private final RiskCalculator riskCalculator;
    private final GEPriceService gePriceService;
    private final GETradingAssistantConfig config;
    
    // Ranking weights
    private static final double CONFIDENCE_WEIGHT = 0.35;
    private static final double PROFIT_WEIGHT = 0.30;
    private static final double RISK_REWARD_WEIGHT = 0.20;
    private static final double URGENCY_WEIGHT = 0.15;
    
    @Inject
    public RecommendationEngine(
            TradingSignalService tradingSignalService,
            RiskCalculator riskCalculator,
            GEPriceService gePriceService,
            GETradingAssistantConfig config) {
        this.tradingSignalService = tradingSignalService;
        this.riskCalculator = riskCalculator;
        this.gePriceService = gePriceService;
        this.config = config;
    }
    
    /**
     * Generate top N trading recommendations
     */
    public List<TradingRecommendation> generateRecommendations(
            List<ItemMarketData> marketData,
            int limit,
            long availableCapital,
            RiskProfile riskProfile) {
        
        log.debug("Generating recommendations for {} items with {} gp capital and {} risk profile",
                marketData.size(), availableCapital, riskProfile);
        
        // Generate signals for all items
        List<TradingSignal> allSignals = tradingSignalService.generateSignals(
                marketData, Collections.emptyList(), availableCapital);
        
        // Filter by signal type (BUY signals only for recommendations)
        List<TradingSignal> buySignals = allSignals.stream()
                .filter(signal -> signal.getType() == SignalType.BUY)
                .collect(Collectors.toList());
        
        log.debug("Generated {} buy signals from {} total signals", buySignals.size(), allSignals.size());
        
        // Convert to recommendations with rankings
        List<TradingRecommendation> recommendations = buySignals.stream()
                .map(signal -> createRecommendation(signal, availableCapital))
                .collect(Collectors.toList());
        
        // Filter by risk profile
        recommendations = filterByRiskProfile(recommendations, riskProfile);
        
        // Filter by capital requirements
        recommendations = filterByCapital(recommendations, availableCapital);
        
        // Calculate rankings
        recommendations = calculateRankings(recommendations);
        
        // Sort by ranking score (highest first)
        recommendations.sort(Comparator.comparingDouble(TradingRecommendation::getRankingScore).reversed());
        
        // Assign rank numbers
        for (int i = 0; i < recommendations.size(); i++) {
            recommendations.get(i).setRank(i + 1);
        }
        
        // Return top N
        List<TradingRecommendation> topRecommendations = recommendations.stream()
                .limit(limit)
                .collect(Collectors.toList());
        
        log.debug("Returning {} top recommendations", topRecommendations.size());
        
        return topRecommendations;
    }
    
    /**
     * Get best recommendation (highest ranked)
     */
    public Optional<TradingRecommendation> getBestRecommendation(
            List<ItemMarketData> marketData,
            long availableCapital,
            RiskProfile riskProfile) {
        
        List<TradingRecommendation> recommendations = 
                generateRecommendations(marketData, 1, availableCapital, riskProfile);
        
        return recommendations.isEmpty() ? Optional.empty() : Optional.of(recommendations.get(0));
    }
    
    /**
     * Get recommendations for specific risk profile
     */
    public List<TradingRecommendation> getRecommendationsForRiskProfile(
            List<ItemMarketData> marketData,
            RiskProfile riskProfile,
            long availableCapital) {
        
        // Get more recommendations initially, then filter
        return generateRecommendations(marketData, 20, availableCapital, riskProfile);
    }
    
    /**
     * Filter recommendations by urgency (time-sensitive opportunities)
     */
    public List<TradingRecommendation> getUrgentRecommendations(
            List<ItemMarketData> marketData,
            long availableCapital,
            RiskProfile riskProfile) {
        
        List<TradingRecommendation> recommendations = 
                generateRecommendations(marketData, 50, availableCapital, riskProfile);
        
        // Filter for urgent opportunities (< 30 minutes remaining)
        long thirtyMinutesFromNow = Instant.now().getEpochSecond() + 1800;
        
        return recommendations.stream()
                .filter(rec -> rec.getValidUntil().getEpochSecond() < thirtyMinutesFromNow)
                .limit(10)
                .collect(Collectors.toList());
    }
    
    /**
     * Get high-confidence recommendations only
     */
    public List<TradingRecommendation> getHighConfidenceRecommendations(
            List<ItemMarketData> marketData,
            long availableCapital,
            RiskProfile riskProfile,
            int minConfidence) {
        
        List<TradingRecommendation> recommendations = 
                generateRecommendations(marketData, 50, availableCapital, riskProfile);
        
        return recommendations.stream()
                .filter(rec -> rec.getConfidenceScore() >= minConfidence)
                .limit(10)
                .collect(Collectors.toList());
    }
    
    /**
     * Get recommendations with minimum profit potential
     */
    public List<TradingRecommendation> getHighProfitRecommendations(
            List<ItemMarketData> marketData,
            long availableCapital,
            RiskProfile riskProfile,
            double minProfitPercent) {
        
        List<TradingRecommendation> recommendations = 
                generateRecommendations(marketData, 50, availableCapital, riskProfile);
        
        return recommendations.stream()
                .filter(rec -> rec.getExpectedProfitPercent() >= minProfitPercent)
                .limit(10)
                .collect(Collectors.toList());
    }
    
    // Private helper methods
    
    /**
     * Create a recommendation from a trading signal
     */
    private TradingRecommendation createRecommendation(TradingSignal signal, long availableCapital) {
        // Calculate capital required
        long capitalRequired = (long) signal.getRecommendedBuyPrice() * signal.getRecommendedQuantity();
        
        // Use RiskCalculator to get a more accurate risk assessment
        ItemMarketData marketData = gePriceService.fetchItemPrice(signal.getItemId());
        int enhancedRiskScore = signal.getRiskScore();
        
        if (marketData != null && marketData.getMomentum() != null) {
            // Use the risk calculator to enhance the risk score with current market data
            double calculatedRisk = riskCalculator.calculateRiskScore(marketData, marketData.getMomentum());
            enhancedRiskScore = (int) calculatedRisk;
            log.debug("Enhanced risk score for {}: {} -> {}", signal.getItemName(), signal.getRiskScore(), enhancedRiskScore);
        }
        
        // Calculate risk-reward ratio from signal data
        double riskRewardRatio = calculateRiskRewardRatio(signal);
        
        // Calculate time window
        long timeWindowSeconds = signal.getValidUntil().getEpochSecond() - Instant.now().getEpochSecond();
        String timeWindow = formatTimeWindow(timeWindowSeconds);
        
        // Determine if executable based on capital
        boolean executable = capitalRequired <= availableCapital;
        
        // Get volume and GE limit from market data
        long dailyVolume = marketData != null ? marketData.getVolume() : 0;
        int geLimit = marketData != null ? marketData.getGeLimit() : 0;
        Instant lastBuyTime = marketData != null ? marketData.getLastBuyTime() : Instant.now();
        Instant lastSellTime = marketData != null ? marketData.getLastSellTime() : Instant.now();
        
        return TradingRecommendation.builder()
                .itemId(signal.getItemId())
                .itemName(signal.getItemName())
                .signalType(signal.getType())
                .signalStrength(signal.getStrength())
                .signalUrgency(signal.getUrgency())
                .buyPrice(signal.getRecommendedBuyPrice())
                .sellPrice(signal.getRecommendedSellPrice())
                .lastBuyTime(lastBuyTime)
                .lastSellTime(lastSellTime)
                .quantity(signal.getRecommendedQuantity())
                .dailyVolume(dailyVolume)
                .geLimit(geLimit)
                .expectedProfitGP(signal.getExpectedProfitGP())
                .expectedProfitPercent(signal.getExpectedProfitPercent())
                .confidenceScore(signal.getConfidenceScore())
                .riskLevel(signal.getRisk())
                .riskScore(enhancedRiskScore)  // Use enhanced risk score from RiskCalculator
                .riskRewardRatio(riskRewardRatio)
                .capitalRequired(capitalRequired)
                .executable(executable)
                .reasoning(signal.getReasoning())
                .actionItems(signal.getActionItems())
                .validUntil(signal.getValidUntil())
                .timeWindow(timeWindow)
                .rank(0)  // Will be set after ranking
                .rankingScore(0.0)  // Will be calculated
                .build();
    }
    
    /**
     * Calculate rankings for all recommendations
     */
    private List<TradingRecommendation> calculateRankings(List<TradingRecommendation> recommendations) {
        for (TradingRecommendation rec : recommendations) {
            double score = calculateRankingScore(rec);
            rec.setRankingScore(score);
        }
        return recommendations;
    }
    
    /**
     * Calculate ranking score (0-100)
     */
    private double calculateRankingScore(TradingRecommendation recommendation) {
        // Confidence component (0-35 points)
        double confidenceScore = (recommendation.getConfidenceScore() / 100.0) * (CONFIDENCE_WEIGHT * 100);
        
        // Profit component (0-30 points)
        // Cap at 50% profit for scoring purposes
        double profitPercent = Math.min(recommendation.getExpectedProfitPercent(), 50.0);
        double profitScore = (profitPercent / 50.0) * (PROFIT_WEIGHT * 100);
        
        // Risk-reward component (0-20 points)
        // Cap at 5.0 ratio for scoring purposes
        double riskReward = Math.min(recommendation.getRiskRewardRatio(), 5.0);
        double riskRewardScore = (riskReward / 5.0) * (RISK_REWARD_WEIGHT * 100);
        
        // Urgency component (0-15 points)
        double urgencyScore = calculateUrgencyScore(recommendation) * (URGENCY_WEIGHT * 100);
        
        // Total score (0-100)
        double totalScore = confidenceScore + profitScore + riskRewardScore + urgencyScore;
        
        // Penalty for high risk
        if (recommendation.getRiskLevel() == RiskLevel.HIGH) {
            totalScore *= 0.85;  // 15% penalty
        }
        
        // Bonus for executable recommendations
        if (recommendation.isExecutable()) {
            totalScore *= 1.1;  // 10% bonus
        }
        
        return Math.min(totalScore, 100.0);  // Cap at 100
    }
    
    /**
     * Calculate urgency score (0-1)
     */
    private double calculateUrgencyScore(TradingRecommendation recommendation) {
        long timeRemainingSeconds = recommendation.getValidUntil().getEpochSecond() - 
                                     Instant.now().getEpochSecond();
        
        // Less time = higher urgency score
        if (timeRemainingSeconds < 600) {  // < 10 minutes
            return 1.0;
        } else if (timeRemainingSeconds < 1800) {  // < 30 minutes
            return 0.8;
        } else if (timeRemainingSeconds < 3600) {  // < 1 hour
            return 0.6;
        } else if (timeRemainingSeconds < 7200) {  // < 2 hours
            return 0.4;
        } else {
            return 0.2;
        }
    }
    
    /**
     * Filter recommendations by risk profile
     */
    private List<TradingRecommendation> filterByRiskProfile(
            List<TradingRecommendation> recommendations,
            RiskProfile riskProfile) {
        
        return recommendations.stream()
                .filter(rec -> isAcceptableRisk(rec.getRiskLevel(), riskProfile))
                .collect(Collectors.toList());
    }
    
    /**
     * Check if risk level is acceptable for risk profile
     */
    private boolean isAcceptableRisk(RiskLevel riskLevel, RiskProfile riskProfile) {
        switch (riskProfile) {
            case CONSERVATIVE:
                return riskLevel == RiskLevel.LOW;
            
            case MODERATE:
                return riskLevel != RiskLevel.HIGH;
            
            case AGGRESSIVE:
            default:
                return true;  // Accept all risk levels
        }
    }
    
    /**
     * Filter recommendations by available capital
     */
    private List<TradingRecommendation> filterByCapital(
            List<TradingRecommendation> recommendations,
            long availableCapital) {
        
        // Keep all recommendations but mark executable status
        for (TradingRecommendation rec : recommendations) {
            rec.setExecutable(rec.getCapitalRequired() <= availableCapital);
        }
        
        // Sort executable ones first
        recommendations.sort((r1, r2) -> {
            if (r1.isExecutable() && !r2.isExecutable()) return -1;
            if (!r1.isExecutable() && r2.isExecutable()) return 1;
            return 0;
        });
        
        return recommendations;
    }
    
    /**
     * Calculate risk-reward ratio
     */
    private double calculateRiskRewardRatio(TradingSignal signal) {
        // Potential reward (profit %)
        double reward = signal.getExpectedProfitPercent();
        
        // Potential risk (based on risk score, normalized to percentage)
        double risk = signal.getRiskScore() / 10.0;  // Risk score 0-100 -> 0-10%
        
        if (risk == 0) {
            return 10.0;  // Max ratio if no risk
        }
        
        return Math.min(reward / risk, 10.0);  // Cap at 10:1
    }
    
    /**
     * Format time window as human-readable string
     */
    private String formatTimeWindow(long seconds) {
        if (seconds < 0) {
            return "Expired";
        } else if (seconds < 60) {
            return seconds + " seconds";
        } else if (seconds < 3600) {
            return (seconds / 60) + " minutes";
        } else if (seconds < 86400) {
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            if (minutes > 0) {
                return hours + "h " + minutes + "m";
            }
            return hours + " hours";
        } else {
            long days = seconds / 86400;
            long hours = (seconds % 86400) / 3600;
            if (hours > 0) {
                return days + "d " + hours + "h";
            }
            return days + " days";
        }
    }
    
    /**
     * Generate top N recommendations with default parameters
     * Convenience method for UI
     */
    public List<TradingRecommendation> generateTopRecommendations(int limit) {
        // Fetch real market data from GE
        List<ItemMarketData> marketData = gePriceService.fetchPopularItems();
        
        // Get capital from config
        long availableCapital = config.startingCapital();
        RiskProfile riskProfile = config.riskProfile();
        
        log.debug("Generating top {} recommendations from {} market items with {} gp capital", 
                limit, marketData.size(), availableCapital);
        
        try {
            return generateRecommendations(marketData, limit, availableCapital, riskProfile);
        } catch (Exception e) {
            log.error("Error generating top recommendations", e);
            return Collections.emptyList();
        }
    }
}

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
 * Updated with recency and volume feasibility scoring for quick flips
 */
@Slf4j
@Singleton
public class RecommendationEngine {
    
    private final TradingSignalService tradingSignalService;
    private final RiskCalculator riskCalculator;
    private final GEPriceService gePriceService;
    private final GETradingAssistantConfig config;
    private final GEOfferTrackingService offerTrackingService;
    
    // Ranking weights - Updated to include recency and volume
    private static final double CONFIDENCE_WEIGHT = 0.30;    // Reduced from 0.35
    private static final double PROFIT_WEIGHT = 0.25;         // Reduced from 0.30
    private static final double RISK_REWARD_WEIGHT = 0.15;    // Reduced from 0.20
    private static final double URGENCY_WEIGHT = 0.10;        // Reduced from 0.15
    private static final double RECENCY_WEIGHT = 0.15;        // NEW: How recently traded
    private static final double VOLUME_WEIGHT = 0.05;         // NEW: Volume feasibility
    
    @Inject
    public RecommendationEngine(
            TradingSignalService tradingSignalService,
            RiskCalculator riskCalculator,
            GEPriceService gePriceService,
            GETradingAssistantConfig config,
            GEOfferTrackingService offerTrackingService) {
        this.tradingSignalService = tradingSignalService;
        this.riskCalculator = riskCalculator;
        this.gePriceService = gePriceService;
        this.config = config;
        this.offerTrackingService = offerTrackingService;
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
        
        // Filter by minimum expected profit (if configured)
        recommendations = filterByMinimumProfit(recommendations);
        
        // Filter by capital requirements
        recommendations = filterByCapital(recommendations, availableCapital);
        
        // Filter out items with active GE offers
        recommendations = filterByActiveOffers(recommendations);
        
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
        
        return recommendations.isEmpty() ? 
                Optional.empty() : Optional.of(recommendations.get(0));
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
        // Calculate risk-reward ratio
        double riskRewardRatio = calculateRiskRewardRatio(signal);
        
        // Get market data for enhanced risk calculation
        ItemMarketData marketData = gePriceService.getLatestPrice(signal.getItemId());
        
        // Calculate enhanced risk score if market data is available
        int enhancedRiskScore;
        if (marketData != null && marketData.getMomentum() != null) {
            double riskScoreDouble = riskCalculator.calculateRiskScore(marketData, marketData.getMomentum());
            enhancedRiskScore = (int) riskScoreDouble;
        } else {
            // Fall back to signal's risk score if market data unavailable
            enhancedRiskScore = signal.getRiskScore();
        }
        
        // Calculate capital required
        long capitalRequired = (long) signal.getRecommendedBuyPrice() * signal.getRecommendedQuantity();
        
        // Check if executable with available capital
        boolean executable = capitalRequired <= availableCapital;
        
        // Calculate time window
        long timeWindow = signal.getValidUntil().getEpochSecond() - Instant.now().getEpochSecond();
        String timeWindowStr = formatTimeWindow(timeWindow);
        
        // Get market data for volume and limits (reuse from above)
        int dailyVolume = marketData != null ? (int) marketData.getVolume() : 0;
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
                .timeWindow(timeWindowStr)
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
     * Calculate ranking score (0-100) with recency and volume factors
     * Updated formula to prioritize actively trading items
     */
    private double calculateRankingScore(TradingRecommendation recommendation) {
        // Confidence component (0-30 points)
        double confidenceScore = (recommendation.getConfidenceScore() / 100.0) * (CONFIDENCE_WEIGHT * 100);
        
        // Profit component (0-25 points)
        // Cap at 50% profit for scoring purposes
        double profitPercent = Math.min(recommendation.getExpectedProfitPercent(), 50.0);
        double profitScore = (profitPercent / 50.0) * (PROFIT_WEIGHT * 100);
        
        // Risk-reward component (0-15 points)
        // Cap at 5.0 ratio for scoring purposes
        double riskReward = Math.min(recommendation.getRiskRewardRatio(), 5.0);
        double riskRewardScore = (riskReward / 5.0) * (RISK_REWARD_WEIGHT * 100);
        
        // Urgency component (0-10 points)
        double urgencyScore = calculateUrgencyScore(recommendation) * (URGENCY_WEIGHT * 100);
        
        // NEW: Recency component (0-15 points)
        double recencyScore = calculateRecencyScore(recommendation) * (RECENCY_WEIGHT * 100);
        
        // NEW: Volume feasibility component (0-5 points)
        double volumeScore = calculateVolumeScore(recommendation) * (VOLUME_WEIGHT * 100);
        
        // Total score (0-100)
        double totalScore = confidenceScore + profitScore + riskRewardScore + 
                            urgencyScore + recencyScore + volumeScore;
        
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
     * Calculate recency score (0-1) based on how recently the item was traded
     * Items traded more recently = better for quick flips
     */
    private double calculateRecencyScore(TradingRecommendation recommendation) {
        Instant now = Instant.now();
        
        // Get the most recent time (either buy or sell)
        Instant lastBuyTime = recommendation.getLastBuyTime();
        Instant lastSellTime = recommendation.getLastSellTime();
        
        // Handle null cases (default to very old if not available)
        if (lastBuyTime == null && lastSellTime == null) {
            return 0.1;  // Low score for items with no recent trading data
        }
        
        Instant mostRecentTime = lastBuyTime;
        if (lastSellTime != null) {
            if (mostRecentTime == null || lastSellTime.isAfter(mostRecentTime)) {
                mostRecentTime = lastSellTime;
            }
        }
        
        // Handle case where mostRecentTime is still null
        if (mostRecentTime == null) {
            return 0.1;  // Low score for items with no recent trading data
        }
        
        // Calculate time since last trade in seconds
        long secondsSinceLastTrade = now.getEpochSecond() - mostRecentTime.getEpochSecond();
        
        // Scoring based on recency (exponential decay)
        if (secondsSinceLastTrade < 300) {  // < 5 minutes
            return 1.0;  // Excellent - very actively trading
        } else if (secondsSinceLastTrade < 600) {  // < 10 minutes
            return 0.95;
        } else if (secondsSinceLastTrade < 1800) {  // < 30 minutes
            return 0.85;
        } else if (secondsSinceLastTrade < 3600) {  // < 1 hour
            return 0.70;
        } else if (secondsSinceLastTrade < 7200) {  // < 2 hours
            return 0.50;
        } else if (secondsSinceLastTrade < 14400) {  // < 4 hours
            return 0.30;
        } else if (secondsSinceLastTrade < 28800) {  // < 8 hours
            return 0.15;
        } else {
            return 0.05;  // Very stale - not good for quick flips
        }
    }
    
    /**
     * Calculate volume feasibility score (0-1) based on daily volume vs GE limit
     * Higher volume relative to limit = easier to buy/sell quickly
     */
    private double calculateVolumeScore(TradingRecommendation recommendation) {
        long dailyVolume = recommendation.getDailyVolume();
        int geLimit = recommendation.getGeLimit();
        int recommendedQuantity = recommendation.getQuantity();
        
        // Handle edge cases
        if (geLimit <= 0) {
            return 0.5;  // Unknown limit - neutral score
        }
        
        if (dailyVolume <= 0) {
            return 0.3;  // Unknown volume - slightly pessimistic score
        }
        
        // Calculate how much of the GE limit we're trying to buy
        double limitUtilization = (double) recommendedQuantity / geLimit;
        
        // Calculate how much volume is available (volume:limit ratio)
        double volumeRatio = (double) dailyVolume / geLimit;
        
        // Scoring logic:
        // 1. We want HIGH volume relative to limit (easier to trade)
        // 2. We want LOW quantity relative to limit (won't hit limit issues)
        
        double volumeScore;
        if (volumeRatio >= 100) {  // Volume is 100x+ the limit - excellent liquidity
            volumeScore = 1.0;
        } else if (volumeRatio >= 50) {  // Volume is 50x+ the limit - very good
            volumeScore = 0.9;
        } else if (volumeRatio >= 20) {  // Volume is 20x+ the limit - good
            volumeScore = 0.8;
        } else if (volumeRatio >= 10) {  // Volume is 10x+ the limit - decent
            volumeScore = 0.7;
        } else if (volumeRatio >= 5) {  // Volume is 5x+ the limit - okay
            volumeScore = 0.6;
        } else if (volumeRatio >= 2) {  // Volume is 2x+ the limit - marginal
            volumeScore = 0.4;
        } else {  // Volume is less than 2x the limit - poor liquidity
            volumeScore = 0.2;
        }
        
        // Apply penalty if we're trying to buy too much of the limit
        if (limitUtilization > 0.8) {  // Trying to buy > 80% of limit
            volumeScore *= 0.7;  // 30% penalty
        } else if (limitUtilization > 0.5) {  // Trying to buy > 50% of limit
            volumeScore *= 0.85;  // 15% penalty
        }
        
        return volumeScore;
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
     * Filter recommendations by minimum expected profit
     */
    private List<TradingRecommendation> filterByMinimumProfit(
            List<TradingRecommendation> recommendations) {
        
        int minimumProfit = config.minimumExpectedProfit();
        
        log.debug("Filtering recommendations by minimum expected profit: {} GP", minimumProfit);
        
        List<TradingRecommendation> filtered = recommendations.stream()
                .filter(rec -> rec.getExpectedProfitGP() >= minimumProfit)
                .collect(Collectors.toList());
        
        log.debug("Filtered {} recommendations down to {} based on minimum profit", 
                recommendations.size(), filtered.size());
        
        return filtered;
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
     * Filter out recommendations for items with active GE offers
     */
    private List<TradingRecommendation> filterByActiveOffers(
            List<TradingRecommendation> recommendations) {
        
        // Get cached active offer item IDs (thread-safe)
        Set<Integer> activeOfferItemIds = offerTrackingService.getActiveOfferItemIds();
        
        // Filter out recommendations for items with active offers
        List<TradingRecommendation> filtered = recommendations.stream()
                .filter(rec -> !activeOfferItemIds.contains(rec.getItemId()))
                .collect(Collectors.toList());
        
        int removedCount = recommendations.size() - filtered.size();
        if (removedCount > 0) {
            log.debug("Filtered out {} recommendations with active GE offers", removedCount);
        }
        
        return filtered;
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
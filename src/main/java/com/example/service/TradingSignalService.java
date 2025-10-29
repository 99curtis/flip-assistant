package com.example.service;

import com.example.GETradingAssistantConfig;
import com.example.model.*;
import com.example.model.enums.*;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Core service for generating actionable trading signals
 */
@Slf4j
@Singleton
public class TradingSignalService {
    
    private final TechnicalAnalysisService technicalAnalysisService;
    private final MarketConditionAnalyzer marketConditionAnalyzer;
    private final GETradingAssistantConfig config;
    
    @Inject
    public TradingSignalService(
            TechnicalAnalysisService technicalAnalysisService,
            MarketConditionAnalyzer marketConditionAnalyzer,
            GETradingAssistantConfig config) {
        this.technicalAnalysisService = technicalAnalysisService;
        this.marketConditionAnalyzer = marketConditionAnalyzer;
        this.config = config;
    }
    
    /**
     * Generate all trading signals (BUY/SELL/EXIT)
     */
    public List<TradingSignal> generateSignals(List<ItemMarketData> marketDataList, 
                                                 List<FlipPosition> activePositions,
                                                 long availableCapital) {
        List<TradingSignal> signals = new ArrayList<>();
        
        // Generate BUY signals for new opportunities
        signals.addAll(generateBuySignals(marketDataList, availableCapital));
        
        // Generate SELL/EXIT signals for active positions
        signals.addAll(generateSellSignals(activePositions));
        signals.addAll(generateExitSignals(activePositions));
        
        return signals;
    }
    
    /**
     * Generate BUY signals for items showing strong entry opportunities
     */
    public List<TradingSignal> generateBuySignals(List<ItemMarketData> marketDataList, 
                                                    long availableCapital) {
        log.debug("Generating BUY signals for {} items", marketDataList.size());
        
        return marketDataList.stream()
                .filter(data -> data.getMomentum() != null)
                .map(data -> evaluateBuyOpportunity(data, availableCapital))
                .filter(signal -> signal != null)
                .filter(signal -> signal.getStrength() != SignalStrength.WEAK)
                .collect(Collectors.toList());
    }
    
    /**
     * Generate SELL signals for positions that reached profit targets
     */
    public List<TradingSignal> generateSellSignals(List<FlipPosition> positions) {
        log.debug("Generating SELL signals for {} positions", positions.size());
        
        return positions.stream()
                .filter(pos -> pos.isTakeProfitTriggered() || 
                              pos.getCurrentProfitPercent() >= 15.0)
                .map(this::createSellSignal)
                .collect(Collectors.toList());
    }
    
    /**
     * Generate EXIT signals for positions that need to be closed
     */
    public List<TradingSignal> generateExitSignals(List<FlipPosition> positions) {
        log.debug("Generating EXIT signals for {} positions", positions.size());
        
        return positions.stream()
                .filter(this::shouldExitPosition)
                .map(this::createExitSignal)
                .collect(Collectors.toList());
    }
    
    /**
     * Evaluate if an item presents a good BUY opportunity
     */
    private TradingSignal evaluateBuyOpportunity(ItemMarketData data, long availableCapital) {
        MarketMomentum momentum = data.getMomentum();
        
        // Check basic conditions
        if (!isBullishMomentum(momentum)) {
            return null;
        }
        
        if (data.getMarginPercentage() < 5.0) {
            return null;
        }
        
        // Calculate technical indicators for better signal quality
        TechnicalIndicators indicators = technicalAnalysisService.calculateIndicators(data);
        
        // Filter out if technical indicators show bearish signals
        if (indicators != null) {
            // Check RSI - avoid overbought (>70)
            if (indicators.getRsi() > 70) {
                log.debug("Skipping {} - RSI overbought ({})", data.getItemName(), indicators.getRsi());
                return null;
            }
            
            // Check trend direction using price history - must be bullish or neutral
            if (data.getPriceHistory() != null && !data.getPriceHistory().isEmpty()) {
                TrendDirection trend = technicalAnalysisService.determineTrend(data.getPriceHistory());
                if (trend == TrendDirection.DOWN) {
                    log.debug("Skipping {} - downtrend detected", data.getItemName());
                    return null;
                }
            }
        }
        
        // Use MarketConditionAnalyzer for deeper market analysis
        if (!marketConditionAnalyzer.isGoodEntryPoint(data)) {
            log.debug("Skipping {} - market conditions not favorable for entry", data.getItemName());
            return null;
        }
        
        // Calculate signal strength (now enhanced with technical analysis)
        SignalStrength strength = evaluateSignalStrength(data, momentum, indicators);
        if (strength == SignalStrength.WEAK) {
            return null;
        }
        
        // Calculate urgency
        SignalUrgency urgency = calculateSignalUrgency(momentum, data);
        
        // Determine recommended quantity and capital
        int quantity = determineRecommendedQuantity(data, availableCapital);
        if (quantity <= 0) {
            return null;
        }
        
        long recommendedCapital = data.getLastBuyPrice() * quantity;
        
        // Calculate expected profit
        long targetPrice = calculateTargetSellPrice(data);
        double expectedProfitGP = (targetPrice - data.getLastBuyPrice()) * quantity;
        double expectedProfitPercent = ((double)(targetPrice - data.getLastBuyPrice()) / 
                                        data.getLastBuyPrice()) * 100.0;
        
        // Assess risk
        RiskLevel risk = assessRiskLevel(data);
        
        // Generate reasoning
        String reasoning = generateBuyReasoning(data, momentum, strength);
        
        // Generate action items
        List<String> actionItems = generateBuyActionItems(data, quantity);
        
        // Calculate validity window
        Instant validUntil = calculateSignalExpiration(urgency);
        
        // Calculate confidence score (based on signal strength and market conditions)
        int confidenceScore = calculateConfidenceScore(strength, data);
        
        // Calculate risk score (0-100)
        int riskScore = calculateRiskScore(risk, data);
        
        return TradingSignal.builder()
                .itemId(data.getItemId())
                .itemName(data.getItemName())
                .type(SignalType.BUY)
                .strength(strength)
                .urgency(urgency)
                .recommendedBuyPrice(data.getLastBuyPrice())
                .recommendedSellPrice(targetPrice)
                .recommendedQuantity(quantity)
                .recommendedCapital(recommendedCapital)
                .expectedProfitGP(expectedProfitGP)
                .expectedProfitPercent(expectedProfitPercent)
                .reasoning(reasoning)
                .validUntil(validUntil)
                .risk(risk)
                .confidenceScore(confidenceScore)
                .riskScore(riskScore)
                .actionItems(actionItems)
                .createdAt(Instant.now())
                .build();
    }
    
    /**
     * Create a SELL signal for a profitable position
     */
    private TradingSignal createSellSignal(FlipPosition position) {
        List<String> actionItems = new ArrayList<>();
        actionItems.add(String.format("SELL %d x %s", position.getQuantity(), position.getItemName()));
        actionItems.add(String.format("Target: %,d gp", position.getTargetSellPrice()));
        
        String reasoning = String.format("Take-profit reached: %.1f%% (%+,d gp)",
                position.getCurrentProfitPercent(), (long)position.getCurrentProfitGP());
        
        return TradingSignal.builder()
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .type(SignalType.SELL)
                .strength(SignalStrength.STRONG)
                .urgency(SignalUrgency.HIGH)
                .recommendedBuyPrice(position.getBuyPrice())
                .recommendedSellPrice(position.getCurrentMarketPrice())
                .recommendedQuantity(position.getQuantity())
                .recommendedCapital(0)
                .expectedProfitGP(position.getCurrentProfitGP())
                .expectedProfitPercent(position.getCurrentProfitPercent())
                .reasoning(reasoning)
                .validUntil(Instant.now().plusSeconds(3600))
                .risk(RiskLevel.LOW)
                .confidenceScore(85)
                .riskScore(15)
                .actionItems(actionItems)
                .createdAt(Instant.now())
                .build();
    }
    
    /**
     * Create an EXIT signal for a position that needs to be closed
     */
    private TradingSignal createExitSignal(FlipPosition position) {
        String exitReason = determineExitReason(position);
        SignalUrgency urgency = position.isStopLossTriggered() ? 
                SignalUrgency.IMMEDIATE : SignalUrgency.HIGH;
        
        List<String> actionItems = new ArrayList<>();
        actionItems.add("⚠️ EXIT NOW");
        actionItems.add(String.format("SELL %d x %s", position.getQuantity(), position.getItemName()));
        actionItems.add(String.format("Market: %,d gp", position.getCurrentMarketPrice()));
        
        int confidenceScore = position.isStopLossTriggered() ? 95 : 80;
        int riskScore = position.isStopLossTriggered() ? 90 : 70;
        
        return TradingSignal.builder()
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .type(SignalType.EXIT)
                .strength(SignalStrength.STRONG)
                .urgency(urgency)
                .recommendedBuyPrice(position.getBuyPrice())
                .recommendedSellPrice(position.getCurrentMarketPrice())
                .recommendedQuantity(position.getQuantity())
                .recommendedCapital(0)
                .expectedProfitGP(position.getCurrentProfitGP())
                .expectedProfitPercent(position.getCurrentProfitPercent())
                .reasoning(exitReason)
                .validUntil(Instant.now().plusSeconds(900)) // 15 minutes
                .risk(RiskLevel.HIGH)
                .confidenceScore(confidenceScore)
                .riskScore(riskScore)
                .actionItems(actionItems)
                .createdAt(Instant.now())
                .build();
    }
    
    /**
     * Evaluate the strength of a trading signal (enhanced with technical analysis)
     */
    public SignalStrength evaluateSignalStrength(ItemMarketData data, MarketMomentum momentum, 
                                                   TechnicalIndicators indicators) {
        int score = 0;
        
        // Check momentum strength
        if (momentum.getStrength() == TrendStrength.VERY_STRONG_UP || 
            momentum.getStrength() == TrendStrength.VERY_STRONG_DOWN) {
            score += 3;
        } else if (momentum.getStrength() == TrendStrength.STRONG_UP || 
                   momentum.getStrength() == TrendStrength.STRONG_DOWN) {
            score += 2;
        } else if (momentum.getStrength() == TrendStrength.MODERATE_UP || 
                   momentum.getStrength() == TrendStrength.MODERATE_DOWN) {
            score += 1;
        }
        
        // Check volume pattern
        if (momentum.getVolumePattern() == VolumePattern.INCREASING) {
            score += 2;
        } else if (momentum.getVolumePattern() == VolumePattern.STABLE) {
            score += 1;
        }
        
        // Check margin
        if (data.getMarginPercentage() >= 15.0) {
            score += 2;
        } else if (data.getMarginPercentage() >= 10.0) {
            score += 1;
        }
        
        // Check liquidity
        if (data.getLiquidity() == VolumeLevel.HIGH || 
            data.getLiquidity() == VolumeLevel.VERY_HIGH) {
            score += 1;
        }
        
        // NEW: Add technical analysis indicators
        if (indicators != null) {
            // RSI in optimal range for buying (30-50) adds confidence
            if (indicators.getRsi() >= 30 && indicators.getRsi() <= 50) {
                score += 2;
            } else if (indicators.getRsi() >= 50 && indicators.getRsi() <= 60) {
                score += 1;
            }
            
            // MACD bullish crossover (MACD > signal)
            if (indicators.getMacd() > indicators.getMacdSignal()) {
                score += 2;
            }
            
            // Price above EMA indicates uptrend
            double currentPrice = data.getLastSellPrice();
            if (indicators.getEma12() > 0 && currentPrice > indicators.getEma12()) {
                score += 1;
            }
        }
        
        // Determine strength based on score
        if (score >= 8) {
            return SignalStrength.STRONG;
        } else if (score >= 4) {
            return SignalStrength.MODERATE;
        } else {
            return SignalStrength.WEAK;
        }
    }
    
    /**
     * Calculate urgency level based on market conditions
     */
    public SignalUrgency calculateSignalUrgency(MarketMomentum momentum, ItemMarketData data) {
        // Check for rapid momentum acceleration
        if (Math.abs(momentum.getAcceleration()) > 0.5) {
            return SignalUrgency.IMMEDIATE;
        }
        
        // Check for volume spike
        if (momentum.getVolumePattern() == VolumePattern.VOLATILE) {
            return SignalUrgency.HIGH;
        }
        
        // Check for strong momentum
        if (momentum.getStrength() == TrendStrength.VERY_STRONG_UP || 
            momentum.getStrength() == TrendStrength.VERY_STRONG_DOWN) {
            return SignalUrgency.HIGH;
        }
        
        // Check if reversal is likely
        if (momentum.isReversalLikely()) {
            return SignalUrgency.MEDIUM;
        }
        
        return SignalUrgency.LOW;
    }
    
    /**
     * Determine recommended quantity based on capital and item data
     */
    public int determineRecommendedQuantity(ItemMarketData data, long availableCapital) {
        if (availableCapital <= 0) {
            return 0;
        }
        
        // Get max capital allocation from config (default 20%)
        double maxAllocationPercent = config.maxCapitalPerTrade() / 100.0;
        long maxCapitalForTrade = (long)(availableCapital * maxAllocationPercent);
        
        // Calculate quantity
        int quantity = (int)(maxCapitalForTrade / data.getLastBuyPrice());
        
        // Respect GE limit
        quantity = Math.min(quantity, data.getGeLimit());
        
        // Ensure minimum viable quantity
        if (data.getLastBuyPrice() > 100000) {
            quantity = Math.max(quantity, 1);
        } else {
            quantity = Math.max(quantity, 10);
        }
        
        return quantity;
    }
    
    /**
     * Calculate recommended capital allocation
     */
    public long calculateRecommendedCapital(ItemMarketData data, int quantity) {
        return data.getLastBuyPrice() * quantity;
    }
    
    /**
     * Generate action items for a BUY signal
     */
    public List<String> generateBuyActionItems(ItemMarketData data, int quantity) {
        List<String> items = new ArrayList<>();
        items.add(String.format("BUY %d x %s", quantity, data.getItemName()));
        items.add(String.format("Price: %,d gp", data.getLastBuyPrice()));
        items.add(String.format("Target: %,d gp", calculateTargetSellPrice(data)));
        
        return items;
    }
    
    // Helper methods
    
    private boolean isBullishMomentum(MarketMomentum momentum) {
        return momentum.getStrength() == TrendStrength.STRONG_UP || 
               momentum.getStrength() == TrendStrength.VERY_STRONG_UP ||
               momentum.getStrength() == TrendStrength.MODERATE_UP;
    }
    
    private boolean shouldExitPosition(FlipPosition position) {
        // Stop-loss triggered
        if (position.isStopLossTriggered()) {
            return true;
        }
        
        // Position held too long (24 hours default)
        long hoursSinceEntry = (Instant.now().getEpochSecond() - 
                                position.getPositionOpenedAt().getEpochSecond()) / 3600;
        if (hoursSinceEntry >= 24) {
            return true;
        }
        
        // Health is critical
        if (position.getHealth() == PositionHealth.CRITICAL) {
            return true;
        }
        
        return false;
    }
    
    private String determineExitReason(FlipPosition position) {
        if (position.isStopLossTriggered()) {
            return String.format("⚠️ STOP-LOSS TRIGGERED at %,d gp. Exit now to limit loss to %.1f%%",
                    position.getStopLossPrice(), 
                    Math.abs(position.getCurrentProfitPercent()));
        }
        
        long hoursSinceEntry = (Instant.now().getEpochSecond() - 
                                position.getPositionOpenedAt().getEpochSecond()) / 3600;
        if (hoursSinceEntry >= 24) {
            return "Time limit exceeded (24h). Exit to free up capital for better opportunities.";
        }
        
        if (position.getHealth() == PositionHealth.CRITICAL) {
            return "Position health critical - market conditions deteriorating. Exit recommended.";
        }
        
        return "Exit signal triggered - conditions no longer favorable.";
    }
    
    private long calculateTargetSellPrice(ItemMarketData data) {
        // Use the instant sell price (lastSellPrice) as the target
        // This represents the real margin you can achieve right now
        return data.getLastSellPrice();
    }
    
    private RiskLevel assessRiskLevel(ItemMarketData data) {
        int riskScore = 0;
        
        // High volatility = higher risk
        if (data.getVolatility() > 0.15) {
            riskScore += 2;
        } else if (data.getVolatility() > 0.08) {
            riskScore += 1;
        }
        
        // Low liquidity = higher risk
        if (data.getLiquidity() == VolumeLevel.LOW || 
            data.getLiquidity() == VolumeLevel.VERY_LOW) {
            riskScore += 2;
        }
        
        // High price items = higher risk
        if (data.getLastBuyPrice() > 1000000) {
            riskScore += 1;
        }
        
        if (riskScore >= 4) {
            return RiskLevel.HIGH;
        } else if (riskScore >= 2) {
            return RiskLevel.MEDIUM;
        } else {
            return RiskLevel.LOW;
        }
    }
    
    private String generateBuyReasoning(ItemMarketData data, MarketMomentum momentum, 
                                        SignalStrength strength) {
        StringBuilder reasoning = new StringBuilder();
        
        if (strength == SignalStrength.STRONG) {
            reasoning.append("Strong uptrend");
        } else {
            reasoning.append("Moderate uptrend");
        }
        
        if (momentum.getVolumePattern() == VolumePattern.INCREASING) {
            reasoning.append(" + volume spike");
        }
        
        if (data.getMarginPercentage() >= 15.0) {
            reasoning.append(" + excellent margin");
        } else if (data.getMarginPercentage() >= 10.0) {
            reasoning.append(" + good margin");
        }
        
        if (momentum.getPhase() == MarketPhase.ACCUMULATION || 
            momentum.getPhase() == MarketPhase.MARKUP) {
            reasoning.append(" + favorable market phase");
        }
        
        return reasoning.toString();
    }
    
    private Instant calculateSignalExpiration(SignalUrgency urgency) {
        Instant now = Instant.now();
        switch (urgency) {
            case IMMEDIATE:
                return now.plusSeconds(900); // 15 minutes
            case HIGH:
                return now.plusSeconds(3600); // 1 hour
            case MEDIUM:
                return now.plusSeconds(21600); // 6 hours
            case LOW:
            default:
                return now.plusSeconds(86400); // 24 hours
        }
    }
    
    /**
     * Calculate confidence score (0-100) based on signal strength and market data
     */
    private int calculateConfidenceScore(SignalStrength strength, ItemMarketData data) {
        int score = 0;
        
        // Base score from signal strength (with more variation)
        switch (strength) {
            case STRONG:
                score = 75; // Start at 75 instead of 80
                break;
            case MODERATE:
                score = 55; // Start at 55 instead of 60
                break;
            case WEAK:
                score = 35; // Start at 35 instead of 40
                break;
        }
        
        // Bonus for high margin (increased variation)
        if (data.getMarginPercentage() >= 20.0) {
            score += 15;
        } else if (data.getMarginPercentage() >= 15.0) {
            score += 10;
        } else if (data.getMarginPercentage() >= 10.0) {
            score += 5;
        } else if (data.getMarginPercentage() >= 5.0) {
            score += 2;
        }
        
        // Bonus for high volume (increased variation)
        if (data.getVolume() > 2000) {
            score += 12;
        } else if (data.getVolume() > 1000) {
            score += 8;
        } else if (data.getVolume() > 500) {
            score += 4;
        } else if (data.getVolume() > 100) {
            score += 2;
        }
        
        // Bonus for low volatility (more predictable = higher confidence)
        if (data.getVolatility() > 0) { // Check if volatility data exists
            if (data.getVolatility() < 0.05) {
                score += 8;
            } else if (data.getVolatility() < 0.10) {
                score += 4;
            } else if (data.getVolatility() > 0.30) {
                score -= 5; // Penalty for high volatility
            }
        }
        
        // Bonus for strong momentum alignment
        if (data.getMomentum() != null) {
            double momentumValue = data.getMomentum().getMomentum();
            if (Math.abs(momentumValue) > 0.10) {
                score += 5; // Strong trend
            } else if (Math.abs(momentumValue) < 0.02) {
                score -= 3; // Weak trend
            }
        }
        
        return Math.min(Math.max(score, 10), 100); // Clamp between 10 and 100
    }
    
    /**
     * Calculate risk score (0-100) based on risk level and market data
     */
    private int calculateRiskScore(RiskLevel risk, ItemMarketData data) {
        int score = 0;
        
        // Base score from risk level
        switch (risk) {
            case HIGH:
                score = 70;
                break;
            case MEDIUM:
                score = 40;
                break;
            case LOW:
                score = 15;
                break;
        }
        
        // Increase score for high price items (more risk)
        if (data.getLastBuyPrice() > 10_000_000) {
            score += 20;
        } else if (data.getLastBuyPrice() > 1_000_000) {
            score += 10;
        }
        
        // Decrease score for high volume (less risk)
        if (data.getVolume() > 1000) {
            score -= 10;
        }
        
        return Math.max(0, Math.min(score, 100));
    }
}

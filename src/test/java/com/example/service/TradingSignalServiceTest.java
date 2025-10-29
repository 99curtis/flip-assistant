package com.example.service;

import com.example.GETradingAssistantConfig;
import com.example.model.*;
import com.example.model.enums.*;
import org.junit.Before;
import org.junit.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Test TradingSignalService signal generation
 */
public class TradingSignalServiceTest {
    
    private TradingSignalService tradingSignalService;
    private TechnicalAnalysisService technicalAnalysisService;
    private MarketConditionAnalyzer marketConditionAnalyzer;
    private GETradingAssistantConfig mockConfig;
    
    @Before
    public void setUp() {
        technicalAnalysisService = new TechnicalAnalysisService();
        marketConditionAnalyzer = new MarketConditionAnalyzer(technicalAnalysisService);
        
        // Create mock config with 20% allocation for tests
        mockConfig = new GETradingAssistantConfig() {
            @Override
            public int maxCapitalPerTrade() {
                return 20; // 20% for tests
            }
        };
        
        tradingSignalService = new TradingSignalService(technicalAnalysisService, marketConditionAnalyzer, mockConfig);
    }
    
    @Test
    public void testGenerateBuySignal_WithBullishMomentum() {
        // Create test data with bullish momentum
        ItemMarketData data = createTestItemData(
                1000, // item id
                "Test Item",
                1000L, // buy price
                1200L, // sell price
                200, // margin
                20.0, // margin %
                TrendDirection.UP,
                TrendDirection.UP,
                TrendDirection.UP
        );
        
        // Add bullish momentum
        MarketMomentum momentum = MarketMomentum.builder()
                .strength(TrendStrength.STRONG_UP)
                .momentum(10.0)
                .acceleration(2.0)
                .volumePattern(VolumePattern.INCREASING)
                .phase(MarketPhase.MARKUP)
                .volatility(0.05)
                .reversalLikely(false)
                .lastUpdated(Instant.now())
                .build();
        
        data = ItemMarketData.builder()
                .itemId(data.getItemId())
                .itemName(data.getItemName())
                .lastBuyPrice(data.getLastBuyPrice())
                .lastSellPrice(data.getLastSellPrice())
                .margin(data.getMargin())
                .marginPercentage(data.getMarginPercentage())
                .volume(10000L)
                .geLimit(1000)
                .lastUpdated(Instant.now())
                .priceHistory(createTestPriceHistory())
                .momentum(momentum)
                .volatility(0.05)
                .shortTermTrend(data.getShortTermTrend())
                .mediumTermTrend(data.getMediumTermTrend())
                .longTermTrend(data.getLongTermTrend())
                .competitorEstimate(10)
                .liquidity(VolumeLevel.HIGH)
                .build();
        
        // Generate buy signals
        List<ItemMarketData> dataList = Collections.singletonList(data);
        List<TradingSignal> signals = tradingSignalService.generateBuySignals(dataList, 1000000L);
        
        // Verify signal was generated
        assertNotNull("Signals should not be null", signals);
        assertFalse("Should generate at least one signal", signals.isEmpty());
        
        TradingSignal signal = signals.get(0);
        assertEquals("Signal type should be BUY", SignalType.BUY, signal.getType());
        assertTrue("Expected profit should be positive", signal.getExpectedProfitGP() > 0);
        assertTrue("Recommended quantity should be positive", signal.getRecommendedQuantity() > 0);
        assertNotNull("Should have action items", signal.getActionItems());
        assertFalse("Action items should not be empty", signal.getActionItems().isEmpty());
    }
    
    @Test
    public void testEvaluateSignalStrength_Strong() {
        ItemMarketData data = createTestItemData(
                1001,
                "Strong Signal Item",
                5000L,
                6000L,
                1000,
                20.0,
                TrendDirection.UP,
                TrendDirection.UP,
                TrendDirection.UP
        );
        
        MarketMomentum momentum = MarketMomentum.builder()
                .strength(TrendStrength.VERY_STRONG_UP)
                .momentum(20.0)
                .acceleration(5.0)
                .volumePattern(VolumePattern.INCREASING)
                .phase(MarketPhase.MARKUP)
                .volatility(0.03)
                .reversalLikely(false)
                .lastUpdated(Instant.now())
                .build();
        
        data = addMomentumToData(data, momentum);
        
        // Create technical indicators for the new signature
        TechnicalIndicators indicators = TechnicalIndicators.builder()
                .rsi(55.0)
                .momentum(20.0)
                .macd(5.0)
                .macdSignal(3.0)
                .macdHistogram(2.0)
                .build();
        
        SignalStrength strength = tradingSignalService.evaluateSignalStrength(data, momentum, indicators);
        
        assertEquals("Should generate STRONG signal", SignalStrength.STRONG, strength);
    }
    
    @Test
    public void testCalculateSignalUrgency_Immediate() {
        MarketMomentum momentum = MarketMomentum.builder()
                .strength(TrendStrength.VERY_STRONG_UP)
                .momentum(15.0)
                .acceleration(0.6) // High acceleration
                .volumePattern(VolumePattern.INCREASING)
                .phase(MarketPhase.MARKUP)
                .volatility(0.05)
                .reversalLikely(false)
                .lastUpdated(Instant.now())
                .build();
        
        ItemMarketData data = createSimpleItemData();
        
        SignalUrgency urgency = tradingSignalService.calculateSignalUrgency(momentum, data);
        
        assertEquals("High acceleration should trigger IMMEDIATE urgency", 
                SignalUrgency.IMMEDIATE, urgency);
    }
    
    @Test
    public void testDetermineRecommendedQuantity_RespectsCapital() {
        ItemMarketData data = createSimpleItemData();
        
        long availableCapital = 100000L; // 100k gp
        int quantity = tradingSignalService.determineRecommendedQuantity(data, availableCapital);
        
        long totalCost = quantity * data.getLastBuyPrice();
        
        assertTrue("Quantity should be positive", quantity > 0);
        assertTrue("Should not exceed 20% of capital", 
                totalCost <= availableCapital * 0.20);
    }
    
    @Test
    public void testGenerateExitSignal_StopLossTriggered() {
        FlipPosition position = FlipPosition.builder()
                .itemId(2000)
                .itemName("Exit Test Item")
                .quantity(100)
                .buyPrice(5000L)
                .targetSellPrice(6000L)
                .currentMarketPrice(4600L)
                .buyStatus(PositionStatus.CLOSED)
                .sellStatus(PositionStatus.ACTIVE)
                .positionOpenedAt(Instant.now().minusSeconds(3600))
                .estimatedExitTime(Instant.now().plusSeconds(3600))
                .currentProfitGP(-40000.0)
                .currentProfitPercent(-8.0)
                .stopLossPrice(4650L)
                .takeProfitPrice(6000L)
                .stopLossTriggered(true)
                .takeProfitTriggered(false)
                .entryCondition("Test entry")
                .currentCondition("Stop-loss triggered")
                .events(new ArrayList<>())
                .health(PositionHealth.CRITICAL)
                .build();
        
        List<TradingSignal> exitSignals = tradingSignalService.generateExitSignals(
                Collections.singletonList(position));
        
        assertFalse("Should generate exit signal", exitSignals.isEmpty());
        
        TradingSignal signal = exitSignals.get(0);
        assertEquals("Signal type should be EXIT", SignalType.EXIT, signal.getType());
        assertTrue("Urgency should be IMMEDIATE for stop-loss", 
                signal.getUrgency() == SignalUrgency.IMMEDIATE);
        assertTrue("Reasoning should mention stop-loss", 
                signal.getReasoning().contains("STOP-LOSS"));
    }
    
    // Helper methods
    
    private ItemMarketData createTestItemData(int itemId, String itemName, 
                                               long buyPrice, long sellPrice,
                                               int margin, double marginPercent,
                                               TrendDirection shortTrend,
                                               TrendDirection mediumTrend,
                                               TrendDirection longTrend) {
        return ItemMarketData.builder()
                .itemId(itemId)
                .itemName(itemName)
                .lastBuyPrice(buyPrice)
                .lastSellPrice(sellPrice)
                .margin(margin)
                .marginPercentage(marginPercent)
                .volume(5000L)
                .geLimit(1000)
                .lastUpdated(Instant.now())
                .priceHistory(createTestPriceHistory())
                .momentum(null)
                .volatility(0.05)
                .shortTermTrend(shortTrend)
                .mediumTermTrend(mediumTrend)
                .longTermTrend(longTrend)
                .competitorEstimate(20)
                .liquidity(VolumeLevel.MEDIUM)
                .build();
    }
    
    private ItemMarketData createSimpleItemData() {
        return createTestItemData(
                1500,
                "Simple Test Item",
                1000L,
                1200L,
                200,
                20.0,
                TrendDirection.UP,
                TrendDirection.UP,
                TrendDirection.NEUTRAL
        );
    }
    
    private ItemMarketData addMomentumToData(ItemMarketData data, MarketMomentum momentum) {
        return ItemMarketData.builder()
                .itemId(data.getItemId())
                .itemName(data.getItemName())
                .lastBuyPrice(data.getLastBuyPrice())
                .lastSellPrice(data.getLastSellPrice())
                .margin(data.getMargin())
                .marginPercentage(data.getMarginPercentage())
                .volume(data.getVolume())
                .geLimit(data.getGeLimit())
                .lastUpdated(data.getLastUpdated())
                .priceHistory(data.getPriceHistory())
                .momentum(momentum)
                .volatility(data.getVolatility())
                .shortTermTrend(data.getShortTermTrend())
                .mediumTermTrend(data.getMediumTermTrend())
                .longTermTrend(data.getLongTermTrend())
                .competitorEstimate(data.getCompetitorEstimate())
                .liquidity(data.getLiquidity())
                .build();
    }
    
    private List<PricePoint> createTestPriceHistory() {
        List<PricePoint> history = new ArrayList<>();
        Instant now = Instant.now();
        
        // Create 24 hours of realistic price data with moderate upward trend
        // Mix of ups and downs to get RSI around 55-65 (healthy bullish)
        long[] prices = {
            1000L, 1010L, 995L, 1015L, 1005L, 1025L, 1018L, 1030L,
            1020L, 1032L, 1028L, 1045L, 1038L, 1050L, 1042L, 1055L,
            1048L, 1065L, 1058L, 1070L, 1063L, 1080L, 1075L, 1090L
        };
        
        for (int i = 0; i < prices.length; i++) {
            long basePrice = prices[i];
            history.add(PricePoint.builder()
                    .timestamp(now.minusSeconds(3600L * (prices.length - i)))
                    .buyPrice(basePrice)
                    .sellPrice(basePrice + 200)
                    .margin(200)
                    .volume(500L + (i * 10))
                    .momentum(0.5)
                    .volatility(0.05)
                    .build());
        }
        
        return history;
    }
}

package com.example.service;

import com.example.GETradingAssistantConfig;
import com.example.algorithm.RiskCalculator;
import com.example.model.ItemMarketData;
import com.example.model.TradingRecommendation;
import com.example.model.TradingSignal;
import com.example.model.enums.RiskProfile;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Integration test for RecommendationEngine with real API data
 */
public class RecommendationEngineIntegrationTest {
    
    private RecommendationEngine recommendationEngine;
    private TradingSignalService tradingSignalService;
    private GEPriceService gePriceService;
    private RiskCalculator riskCalculator;
    private TechnicalAnalysisService technicalAnalysisService;
    private MarketConditionAnalyzer marketConditionAnalyzer;
    private OSRSWikiAPIService wikiAPIService;
    private HistoricalDataService historicalDataService;
    private GETradingAssistantConfig mockConfig;
    
    @Before
    public void setUp() {
        System.out.println("\n=== Initializing Services for Recommendation Engine Test ===");
        
        // Initialize all services
        historicalDataService = new HistoricalDataService();
        wikiAPIService = new OSRSWikiAPIService();
        technicalAnalysisService = new TechnicalAnalysisService();
        marketConditionAnalyzer = new MarketConditionAnalyzer(technicalAnalysisService);
        
        // Create mock config
        mockConfig = new GETradingAssistantConfig() {
            @Override
            public int startingCapital() {
                return 10_000_000; // 10M gp for tests
            }
            
            @Override
            public RiskProfile riskProfile() {
                return RiskProfile.MODERATE;
            }
            
            @Override
            public int maxCapitalPerTrade() {
                return 20; // 20% for tests
            }
        };
        
        tradingSignalService = new TradingSignalService(technicalAnalysisService, marketConditionAnalyzer, mockConfig);
        riskCalculator = new RiskCalculator();
        gePriceService = new GEPriceService(historicalDataService, wikiAPIService, technicalAnalysisService);
        
        // Initialize with real market data
        gePriceService.initialize();
        System.out.println("Services initialized\n");
        
        // Create simple GEOfferTrackingService stub
        GEOfferTrackingService offerTracking = new GEOfferTrackingService(null, null, null, mockConfig);
        
        recommendationEngine = new RecommendationEngine(
                tradingSignalService,
                riskCalculator,
                gePriceService,
                mockConfig,
                offerTracking
        );
    }
    
    @Test
    public void testGenerateTopRecommendations() {
        System.out.println("\n=== Test: Generate Top Recommendations ===");
        
        // Generate top 10 recommendations
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(10);
        
        System.out.println("Generated " + recommendations.size() + " recommendations");
        
        // Verify we got recommendations
        assertNotNull("Recommendations should not be null", recommendations);
        assertTrue("Should generate at least 1 recommendation", recommendations.size() > 0);
        assertTrue("Should generate at most 10 recommendations", recommendations.size() <= 10);
        
        // Display recommendations
        for (int i = 0; i < Math.min(5, recommendations.size()); i++) {
            TradingRecommendation rec = recommendations.get(i);
            System.out.println(String.format("\n#%d - %s (ID: %d)", 
                    rec.getRank(), rec.getItemName(), rec.getItemId()));
            System.out.println(String.format("  Buy: %,d gp | Sell: %,d gp", 
                    rec.getBuyPrice(), rec.getSellPrice()));
            System.out.println(String.format("  Quantity: %d", 
                    rec.getQuantity()));
            System.out.println(String.format("  Expected Profit: %,d gp (%.2f%%)", 
                    (long)rec.getExpectedProfitGP(), rec.getExpectedProfitPercent()));
            System.out.println(String.format("  Confidence: %d%% | Risk: %s", 
                    rec.getConfidenceScore(), rec.getRiskLevel()));
            System.out.println(String.format("  Signal: %s %s (urgency: %s)", 
                    rec.getSignalType(), rec.getSignalStrength(), rec.getSignalUrgency()));
            
            // Verify required fields
            assertNotNull("Item name should not be null", rec.getItemName());
            assertTrue("Item ID should be positive", rec.getItemId() > 0);
            assertTrue("Buy price should be positive", rec.getBuyPrice() > 0);
            assertTrue("Sell price should be positive", rec.getSellPrice() > 0);
            assertTrue("Quantity should be positive", rec.getQuantity() > 0);
            assertTrue("Expected profit should be positive", rec.getExpectedProfitGP() > 0);
            assertTrue("Confidence should be between 0-100", 
                    rec.getConfidenceScore() >= 0 && rec.getConfidenceScore() <= 100);
            assertNotNull("Should have risk level", rec.getRiskLevel());
            assertNotNull("Should have signal type", rec.getSignalType());
        }
    }
    
    @Test
    public void testGenerateSignalsFromMarketData() {
        System.out.println("\n=== Test: Generate Signals from Market Data ===");
        
        // Get market data
        List<ItemMarketData> marketData = gePriceService.fetchPopularItems();
        System.out.println("Fetched " + marketData.size() + " items from market");
        
        assertNotNull("Market data should not be null", marketData);
        assertTrue("Should have market data", marketData.size() > 0);
        
        // Generate signals
        List<TradingSignal> signals = tradingSignalService.generateBuySignals(marketData, 10_000_000L);
        System.out.println("Generated " + signals.size() + " buy signals");
        
        assertNotNull("Signals should not be null", signals);
        
        if (signals.isEmpty()) {
            System.out.println("\nWARNING: No buy signals generated!");
            System.out.println("Sample market data (first 5 items):");
            for (int i = 0; i < Math.min(5, marketData.size()); i++) {
                ItemMarketData item = marketData.get(i);
                System.out.println(String.format("  %s: Buy %d | Sell %d | Margin %d (%.2f%%) | Volume %d",
                        item.getItemName(),
                        item.getLastBuyPrice(),
                        item.getLastSellPrice(),
                        item.getMargin(),
                        item.getMarginPercentage(),
                        item.getVolume()));
            }
        } else {
            System.out.println("\nFirst 3 signals:");
            for (int i = 0; i < Math.min(3, signals.size()); i++) {
                TradingSignal signal = signals.get(i);
                System.out.println(String.format("  %s: %s signal - Qty %d @ %d gp (profit: %.0f gp)",
                        signal.getItemName(),
                        signal.getStrength(),
                        signal.getRecommendedQuantity(),
                        signal.getRecommendedBuyPrice(),
                        signal.getExpectedProfitGP()));
            }
        }
    }
}

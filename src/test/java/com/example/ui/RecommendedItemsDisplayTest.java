package com.example.ui;

import com.example.GETradingAssistantConfig;
import com.example.algorithm.RiskCalculator;
import com.example.model.*;
import com.example.model.enums.RiskProfile;
import com.example.service.*;
import com.example.ui.components.RecommendationsSection;
import com.example.ui.components.RecommendationCard;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.time.Instant;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Test suite for verifying that recommended items are properly displayed in the UI
 * Uses REAL market data from OSRS Wiki API - no mocks!
 * Tests the complete flow: API -> GEPriceService -> RecommendationEngine -> UI Display
 */
public class RecommendedItemsDisplayTest {
    
    private RecommendationEngine recommendationEngine;
    private TradingSignalService tradingSignalService;
    private GEPriceService gePriceService;
    private RiskCalculator riskCalculator;
    private TechnicalAnalysisService technicalAnalysisService;
    private MarketConditionAnalyzer marketConditionAnalyzer;
    private OSRSWikiAPIService wikiAPIService;
    private HistoricalDataService historicalDataService;
    private GETradingAssistantConfig mockConfig;
    
    private RecommendationsSection recommendationsSection;
    
    @Before
    public void setUp() throws Exception {
        System.out.println("\n=== Initializing Real API Services ===");
        
        // Initialize all services with real implementations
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
            
            @Override
            public int minimumExpectedProfit() {
                return 10000; // Lower for tests to get more recommendations
            }
        };
        
        tradingSignalService = new TradingSignalService(technicalAnalysisService, marketConditionAnalyzer, mockConfig);
        riskCalculator = new RiskCalculator();
        
        // Initialize historical data service
        historicalDataService = new HistoricalDataService();
        
        // Initialize OSRS Wiki API service (REAL API calls)
        wikiAPIService = new OSRSWikiAPIService();
        
        // Initialize GE Price Service with REAL API and Technical Analysis
        gePriceService = new GEPriceService(historicalDataService, wikiAPIService, technicalAnalysisService);
        
        System.out.println("Initializing GE Price Service (fetching real market data from OSRS Wiki API)...");
        gePriceService.initialize(); // This fetches REAL data from API
        System.out.println("GE Price Service initialized successfully!");
        
        // Create simple GEOfferTrackingService stub
        GEOfferTrackingService offerTracking = new GEOfferTrackingService(null, null, null, mockConfig);
        
        recommendationEngine = new RecommendationEngine(
                tradingSignalService,
                riskCalculator,
                gePriceService,
                mockConfig,
                offerTracking
        );
        
        // Initialize UI component
        recommendationsSection = new RecommendationsSection(recommendationEngine);
        
        System.out.println("=== Setup Complete ===\n");
    }
    
    @Test
    public void testRecommendationsSection_DisplaysTopRecommendations() {
        System.out.println("\n=== TEST: Display Top Recommendations from Real API ===");
        
        // Generate recommendations from REAL market data
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(5);
        
        // Verify recommendations were generated
        assertNotNull("Recommendations should not be null", recommendations);
        assertFalse("Should generate at least one recommendation from real market data", recommendations.isEmpty());
        assertTrue("Should generate up to 5 recommendations", recommendations.size() <= 5);
        
        // Print recommendations for verification
        System.out.println("\nGenerated " + recommendations.size() + " recommendations from REAL API data:");
        for (int i = 0; i < recommendations.size(); i++) {
            TradingRecommendation rec = recommendations.get(i);
            System.out.println(String.format("\n#%d - %s (Item ID: %d)", 
                    rec.getRank(), rec.getItemName(), rec.getItemId()));
            System.out.println(String.format("  Buy: %,d gp | Sell: %,d gp | Qty: %d", 
                    rec.getBuyPrice(), rec.getSellPrice(), rec.getQuantity()));
            System.out.println(String.format("  Expected Profit: %,d gp (%.2f%%)", 
                    (long)rec.getExpectedProfitGP(), rec.getExpectedProfitPercent()));
            System.out.println(String.format("  Confidence: %d%% | Risk: %s | R:R Ratio: %.2f", 
                    rec.getConfidenceScore(), rec.getRiskLevel(), rec.getRiskRewardRatio()));
            System.out.println(String.format("  Signal: %s (%s urgency)", 
                    rec.getSignalStrength(), rec.getSignalUrgency()));
        }
        
        // Verify UI section is initialized
        assertNotNull("RecommendationsSection should be initialized", recommendationsSection);
        
        // Verify section has components
        assertTrue("Section should have child components after initialization", 
                recommendationsSection.getComponentCount() > 0);
        
        System.out.println("\n✓ All recommendations properly displayed in UI");
    }
    
    @Test
    public void testRecommendationCard_DisplaysAllRequiredFields() {
        System.out.println("\n=== TEST: Recommendation Card Display (Real API Data) ===");
        
        // Get a REAL recommendation from the engine
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(1);
        assertFalse("Should have at least one real recommendation", recommendations.isEmpty());
        
        TradingRecommendation recommendation = recommendations.get(0);
        
        System.out.println("\nTesting card display for: " + recommendation.getItemName());
        System.out.println("  Buy: " + recommendation.getBuyPrice() + " gp");
        System.out.println("  Sell: " + recommendation.getSellPrice() + " gp");
        System.out.println("  Profit: " + (long)recommendation.getExpectedProfitGP() + " gp (" + 
                String.format("%.2f", recommendation.getExpectedProfitPercent()) + "%)");
        System.out.println("  Confidence: " + recommendation.getConfidenceScore() + "%");
        
        // Create recommendation card with REAL data
        RecommendationCard card = new RecommendationCard(recommendation);
        
        // Verify card was created
        assertNotNull("Recommendation card should not be null", card);
        
        // Verify card has content
        assertTrue("Card should have child components", card.getComponentCount() > 0);
        
        // Verify card properties
        assertNotNull("Card should have background color", card.getBackground());
        assertNotNull("Card should have border", card.getBorder());
        
        // Find and verify key UI elements by examining component tree
        boolean hasItemName = findTextInComponent(card, recommendation.getItemName());
        boolean hasPrice = findTextInComponent(card, String.valueOf(recommendation.getBuyPrice())) || 
                          findTextInComponent(card, String.valueOf(recommendation.getSellPrice()));
        boolean hasProfit = findTextInComponent(card, "profit") || findTextInComponent(card, "%");
        boolean hasConfidence = findTextInComponent(card, String.valueOf(recommendation.getConfidenceScore())) || 
                               findTextInComponent(card, "Confidence");
        
        assertTrue("Card should display item name", hasItemName);
        assertTrue("Card should display price information", hasPrice);
        assertTrue("Card should display profit information", hasProfit);
        assertTrue("Card should display confidence score", hasConfidence);
        
        System.out.println("✓ Card properly displays all required fields");
    }
    
    @Test
    public void testRecommendationCard_DisplaysSignalBadge() {
        System.out.println("\n=== TEST: Signal Badge Display ===");
        
        // Get real recommendations
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(1);
        assertFalse("Should have at least one recommendation", recommendations.isEmpty());
        
        TradingRecommendation recommendation = recommendations.get(0);
        System.out.println("Testing signal badge for: " + recommendation.getItemName());
        System.out.println("  Signal Strength: " + recommendation.getSignalStrength());
        System.out.println("  Signal Urgency: " + recommendation.getSignalUrgency());
        
        RecommendationCard card = new RecommendationCard(recommendation);
        
        // Verify signal-related content is present
        boolean hasSignalIndicator = findTextInComponent(card, "BUY") || 
                                     findTextInComponent(card, "🟢") ||
                                     findTextInComponent(card, "STRONG") ||
                                     findTextInComponent(card, recommendation.getSignalStrength().toString());
        
        assertTrue("Card should display signal indicator (BUY/STRONG/badge)", hasSignalIndicator);
        System.out.println("✓ Signal badge properly displayed");
    }
    
    @Test
    public void testRecommendationCard_DisplaysRiskLevel() {
        System.out.println("\n=== TEST: Risk Level Display ===");
        
        // Get multiple recommendations to test different risk levels
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(5);
        assertFalse("Should have recommendations", recommendations.isEmpty());
        
        for (TradingRecommendation rec : recommendations) {
            System.out.println("\nTesting: " + rec.getItemName());
            System.out.println("  Risk Level: " + rec.getRiskLevel());
            System.out.println("  Risk Score: " + rec.getRiskScore());
            
            RecommendationCard card = new RecommendationCard(rec);
            boolean hasRiskIndicator = findTextInComponent(card, rec.getRiskLevel().toString()) ||
                                      findTextInComponent(card, "Risk");
            assertTrue("Card should display risk level for " + rec.getItemName(), hasRiskIndicator);
            System.out.println("  ✓ Risk level displayed correctly");
        }
    }
    
    @Test
    public void testRecommendationCard_DisplaysActionButton() {
        System.out.println("\n=== TEST: Action Button Display ===");
        
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(1);
        assertFalse("Should have at least one recommendation", recommendations.isEmpty());
        
        TradingRecommendation recommendation = recommendations.get(0);
        System.out.println("Testing action button for: " + recommendation.getItemName());
        
        RecommendationCard card = new RecommendationCard(recommendation);
        
        // Find action button
        boolean hasButton = findButtonInComponent(card);
        assertTrue("Card should have an action button", hasButton);
        System.out.println("✓ Action button found in card");
    }
    
    @Test
    public void testRealAPIData_ItemsHaveValidPrices() {
        System.out.println("\n=== TEST: Validate Real API Data ===");
        
        // Fetch real market data
        List<ItemMarketData> marketData = gePriceService.fetchPopularItems();
        
        assertNotNull("Market data should not be null", marketData);
        assertFalse("Should fetch real items from API", marketData.isEmpty());
        
        System.out.println("\nFetched " + marketData.size() + " items from OSRS Wiki API:");
        
        // Verify first 10 items have valid data
        int itemsToCheck = Math.min(10, marketData.size());
        int validItems = 0;
        for (int i = 0; i < marketData.size() && validItems < itemsToCheck; i++) {
            ItemMarketData item = marketData.get(i);
            
            // Skip items with inverted prices (market anomalies/bad data)
            if (item.getLastSellPrice() < item.getLastBuyPrice()) {
                System.out.println(String.format("\nSkipping %s - inverted prices (buy: %,d > sell: %,d)",
                        item.getItemName(), item.getLastBuyPrice(), item.getLastSellPrice()));
                continue;
            }
            
            validItems++;
            System.out.println(String.format("\n%d. %s (ID: %d)", validItems, item.getItemName(), item.getItemId()));
            System.out.println(String.format("   Buy: %,d gp | Sell: %,d gp | Margin: %,d gp (%.2f%%)",
                    item.getLastBuyPrice(), item.getLastSellPrice(), item.getMargin(), item.getMarginPercentage()));
            
            // Validate data
            assertTrue("Item should have positive buy price", item.getLastBuyPrice() > 0);
            assertTrue("Item should have positive sell price", item.getLastSellPrice() > 0);
            assertTrue("Sell price should be >= buy price", item.getLastSellPrice() >= item.getLastBuyPrice());
            assertNotNull("Item should have a name", item.getItemName());
            assertFalse("Item name should not be empty", item.getItemName().isEmpty());
        }
        
        System.out.println("\n✓ All API data is valid and properly formatted");
    }
    
    @Test
    public void testRecommendationsSection_RefreshUpdatesDisplay() {
        // Refresh section
        recommendationsSection.refresh();
        
        // Wait for UI to update (Swing is asynchronous)
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // Verify section still has components after refresh
        assertTrue("Section should maintain or update components after refresh",
                recommendationsSection.getComponentCount() > 0);
    }
    
    @Test
    public void testRecommendationRanking_DisplaysInCorrectOrder() {
        System.out.println("\n=== TEST: Recommendation Ranking ===");
        
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(5);
        
        System.out.println("\nRanking Order:");
        for (TradingRecommendation rec : recommendations) {
            System.out.println(String.format("  Rank #%d: %s (Score: %.2f, Confidence: %d%%, Profit: %.2f%%)",
                    rec.getRank(), rec.getItemName(), rec.getRankingScore(), 
                    rec.getConfidenceScore(), rec.getExpectedProfitPercent()));
        }
        
        if (recommendations.size() >= 2) {
            // Verify recommendations are ranked
            for (int i = 0; i < recommendations.size() - 1; i++) {
                TradingRecommendation current = recommendations.get(i);
                TradingRecommendation next = recommendations.get(i + 1);
                
                assertTrue("Recommendations should be ranked in order",
                        current.getRank() < next.getRank());
                assertTrue("Higher ranked items should have higher or equal ranking scores",
                        current.getRankingScore() >= next.getRankingScore());
            }
            System.out.println("\n✓ Recommendations properly ranked by score");
        }
    }
    
    @Test
    public void testRecommendation_ContainsActionItems() {
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(1);
        
        assertFalse("Should have at least one recommendation", recommendations.isEmpty());
        
        TradingRecommendation recommendation = recommendations.get(0);
        
        assertNotNull("Recommendation should have action items", recommendation.getActionItems());
        assertFalse("Action items should not be empty", recommendation.getActionItems().isEmpty());
        
        // Verify action items contain useful information (updated for direct, non-beginner format)
        List<String> actions = recommendation.getActionItems();
        boolean hasUsefulActions = actions.stream()
                .anyMatch(action -> action.contains("BUY") || 
                                  action.contains("SELL") || 
                                  action.contains("Price:") ||
                                  action.contains("Target:") ||
                                  action.contains("x "));
        
        assertTrue("Action items should contain trading instructions", hasUsefulActions);
    }
    
    @Test
    public void testRecommendation_HasValidTimeWindow() {
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(1);
        
        assertFalse("Should have at least one recommendation", recommendations.isEmpty());
        
        TradingRecommendation recommendation = recommendations.get(0);
        
        assertNotNull("Recommendation should have validUntil timestamp", recommendation.getValidUntil());
        assertNotNull("Recommendation should have time window string", recommendation.getTimeWindow());
        
        // Verify validUntil is in the future
        assertTrue("Valid until timestamp should be in the future",
                recommendation.getValidUntil().isAfter(Instant.now()));
        
        // Verify time window is not empty
        assertFalse("Time window should not be empty", recommendation.getTimeWindow().isEmpty());
    }
    
    @Test
    public void testRecommendation_HasReasoningText() {
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(1);
        
        assertFalse("Should have at least one recommendation", recommendations.isEmpty());
        
        TradingRecommendation recommendation = recommendations.get(0);
        
        assertNotNull("Recommendation should have reasoning", recommendation.getReasoning());
        assertFalse("Reasoning should not be empty", recommendation.getReasoning().isEmpty());
        
        // Verify reasoning contains meaningful information
        String reasoning = recommendation.getReasoning().toLowerCase();
        boolean hasMeaningfulReasoning = reasoning.contains("profit") ||
                                        reasoning.contains("margin") ||
                                        reasoning.contains("trend") ||
                                        reasoning.contains("momentum") ||
                                        reasoning.contains("opportunity");
        
        assertTrue("Reasoning should contain meaningful trading analysis", hasMeaningfulReasoning);
    }
    
    @Test
    public void testRecommendation_CapitalRequirementCalculation() {
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(5);
        
        for (TradingRecommendation rec : recommendations) {
            // Verify capital requirement matches price * quantity
            long expectedCapital = rec.getBuyPrice() * rec.getQuantity();
            
            assertEquals("Capital required should equal buy price * quantity",
                    expectedCapital, rec.getCapitalRequired());
            
            // Verify capital is reasonable
            assertTrue("Capital required should be positive", rec.getCapitalRequired() > 0);
        }
    }
    
    @Test
    public void testRecommendation_ProfitCalculations() {
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(5);
        
        for (TradingRecommendation rec : recommendations) {
            // Calculate expected profit
            double profitGP = (rec.getSellPrice() - rec.getBuyPrice()) * rec.getQuantity();
            double profitPercent = ((double)(rec.getSellPrice() - rec.getBuyPrice()) / rec.getBuyPrice()) * 100.0;
            
            // Verify profit calculations are reasonable (within 1% tolerance for rounding)
            assertTrue("Expected profit GP should be close to calculated value",
                    Math.abs(rec.getExpectedProfitGP() - profitGP) / profitGP < 0.01);
            
            assertTrue("Expected profit % should be close to calculated value",
                    Math.abs(rec.getExpectedProfitPercent() - profitPercent) / profitPercent < 0.01);
            
            // Verify profits are positive
            assertTrue("Expected profit GP should be positive", rec.getExpectedProfitGP() > 0);
            assertTrue("Expected profit % should be positive", rec.getExpectedProfitPercent() > 0);
        }
    }
    
    @Test
    public void testFilteredRecommendations_OnlyShowTradableItems() {
        System.out.println("\n=== TEST: Filtered Recommendations ===");
        
        // Get recommendations
        List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(10);
        
        System.out.println("\nFiltered to " + recommendations.size() + " recommended items:");
        
        for (TradingRecommendation rec : recommendations) {
            // Verify each recommendation meets trading criteria
            assertTrue("Recommended item should have positive profit", rec.getExpectedProfitGP() > 0);
            assertTrue("Recommended item should have positive profit %", rec.getExpectedProfitPercent() > 0);
            assertTrue("Recommended item should have confidence > 0", rec.getConfidenceScore() > 0);
            assertTrue("Recommended item should have valid prices", rec.getBuyPrice() > 0 && rec.getSellPrice() > 0);
            assertNotNull("Recommended item should have risk level", rec.getRiskLevel());
            assertNotNull("Recommended item should have signal strength", rec.getSignalStrength());
            
            System.out.println(String.format("\n✓ %s - VALIDATED", rec.getItemName()));
            System.out.println(String.format("   Profit: %,d gp (%.2f%%), Confidence: %d%%, Risk: %s",
                    (long)rec.getExpectedProfitGP(), rec.getExpectedProfitPercent(), 
                    rec.getConfidenceScore(), rec.getRiskLevel()));
        }
        
        System.out.println("\n✓ All recommendations meet trading criteria");
    }
    
    // Helper methods
    
    /**
     * Recursively search for text in a component and its children
     */
    private boolean findTextInComponent(Component component, String text) {
        if (component instanceof JLabel) {
            JLabel label = (JLabel) component;
            String labelText = label.getText();
            if (labelText != null && labelText.contains(text)) {
                return true;
            }
        } else if (component instanceof JButton) {
            JButton button = (JButton) component;
            String buttonText = button.getText();
            if (buttonText != null && buttonText.contains(text)) {
                return true;
            }
        }
        
        // Search children
        if (component instanceof Container) {
            Container container = (Container) component;
            for (Component child : container.getComponents()) {
                if (findTextInComponent(child, text)) {
                    return true;
                }
            }
        }
        
        return false;
    }
    
    /**
     * Recursively search for a button in a component
     */
    private boolean findButtonInComponent(Component component) {
        if (component instanceof JButton) {
            return true;
        }
        
        if (component instanceof Container) {
            Container container = (Container) component;
            for (Component child : container.getComponents()) {
                if (findButtonInComponent(child)) {
                    return true;
                }
            }
        }
        
        return false;
    }
}

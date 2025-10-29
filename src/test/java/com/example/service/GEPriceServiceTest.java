package com.example.service;

import com.example.model.ItemMarketData;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Test GEPriceService integration with real API data
 */
public class GEPriceServiceTest {
    
    private GEPriceService gePriceService;
    private OSRSWikiAPIService wikiAPIService;
    private HistoricalDataService historicalDataService;
    private TechnicalAnalysisService technicalAnalysisService;
    
    @Before
    public void setUp() {
        System.out.println("\n=== Initializing Services ===");
        
        // Initialize services
        wikiAPIService = new OSRSWikiAPIService();
        historicalDataService = new HistoricalDataService();
        technicalAnalysisService = new TechnicalAnalysisService();
        
        gePriceService = new GEPriceService(historicalDataService, wikiAPIService, technicalAnalysisService);
        
        // Initialize with real API data
        gePriceService.initialize();
        System.out.println("Services initialized\n");
    }
    
    @Test
    public void testFetchPopularItems() {
        System.out.println("=== Test: Fetch Popular Items ===");
        
        // Fetch market data for popular items
        List<ItemMarketData> marketData = gePriceService.fetchPopularItems();
        
        assertNotNull("Market data should not be null", marketData);
        assertFalse("Market data should not be empty", marketData.isEmpty());
        assertTrue("Should fetch at least 10 items", marketData.size() >= 10);
        
        System.out.println("Fetched " + marketData.size() + " popular items\n");
        
        // Display first 10 items with their data
        for (int i = 0; i < Math.min(10, marketData.size()); i++) {
            ItemMarketData item = marketData.get(i);
            
            System.out.println(String.format("%d. %s (ID: %d)", 
                    i + 1, item.getItemName(), item.getItemId()));
            System.out.println(String.format("   Buy: %,d gp | Sell: %,d gp", 
                    item.getLastBuyPrice(), item.getLastSellPrice()));
            System.out.println(String.format("   Margin: %,d gp (%.2f%%)", 
                    item.getMargin(), item.getMarginPercentage()));
            System.out.println(String.format("   Volume: %,d | GE Limit: %d", 
                    item.getVolume(), item.getGeLimit()));
            System.out.println(String.format("   Momentum: %s", 
                    item.getMomentum() != null ? item.getMomentum().getStrength() : "Not calculated"));
            System.out.println();
            
            // Validate item has required data
            assertNotNull("Item should have a name", item.getItemName());
            assertTrue("Item ID should be positive", item.getItemId() > 0);
            assertTrue("Buy price should be positive", item.getLastBuyPrice() > 0);
            assertTrue("Sell price should be positive", item.getLastSellPrice() > 0);
            assertTrue("GE limit should be positive", item.getGeLimit() > 0);
            assertNotNull("Item should have momentum", item.getMomentum());
        }
    }
    
    @Test
    public void testMarketDataConversion() {
        System.out.println("=== Test: Market Data Conversion ===");
        
        List<ItemMarketData> marketData = gePriceService.fetchPopularItems();
        
        assertTrue("Should have at least 5 items", marketData.size() >= 5);
        
        ItemMarketData item = marketData.get(0);
        
        System.out.println("Testing item: " + item.getItemName());
        System.out.println("  Item ID: " + item.getItemId());
        System.out.println("  Buy Price: " + item.getLastBuyPrice() + " gp");
        System.out.println("  Sell Price: " + item.getLastSellPrice() + " gp");
        System.out.println("  Margin: " + item.getMargin() + " gp");
        System.out.println("  Margin %: " + String.format("%.2f%%", item.getMarginPercentage()));
        System.out.println("  GE Limit: " + item.getGeLimit());
        System.out.println("  Volume: " + item.getVolume());
        System.out.println("  Last Updated: " + item.getLastUpdated());
        
        if (item.getMomentum() != null) {
            System.out.println("  Momentum: " + item.getMomentum().getMomentum());
            System.out.println("  Trend Strength: " + item.getMomentum().getStrength());
            System.out.println("  Market Phase: " + item.getMomentum().getPhase());
        }
        
        // Validate all required fields are populated
        assertNotNull("Item name should not be null", item.getItemName());
        assertTrue("Item ID should be > 0", item.getItemId() > 0);
        assertTrue("Buy price should be > 0", item.getLastBuyPrice() > 0);
        assertTrue("Sell price should be > 0", item.getLastSellPrice() > 0);
        assertTrue("Margin should be >= 0", item.getMargin() >= 0);
        assertTrue("Margin % should be >= 0", item.getMarginPercentage() >= 0);
        assertTrue("GE limit should be > 0", item.getGeLimit() > 0);
        assertTrue("Volume should be >= 0", item.getVolume() >= 0);
        assertNotNull("Last updated should not be null", item.getLastUpdated());
        assertNotNull("Momentum should not be null", item.getMomentum());
    }
    
    @Test
    public void testMomentumCalculation() {
        System.out.println("=== Test: Momentum Calculation ===");
        
        List<ItemMarketData> marketData = gePriceService.fetchPopularItems();
        
        int itemsWithMomentum = 0;
        int itemsWithModerateUp = 0;
        int itemsWithStrongUp = 0;
        
        for (ItemMarketData item : marketData) {
            if (item.getMomentum() != null) {
                itemsWithMomentum++;
                
                String strength = item.getMomentum().getStrength().toString();
                if (strength.contains("MODERATE_UP")) {
                    itemsWithModerateUp++;
                    System.out.println("MODERATE_UP: " + item.getItemName() + 
                            " (Margin: " + String.format("%.1f%%", item.getMarginPercentage()) + ")");
                } else if (strength.contains("STRONG_UP")) {
                    itemsWithStrongUp++;
                    System.out.println("STRONG_UP: " + item.getItemName() + 
                            " (Margin: " + String.format("%.1f%%", item.getMarginPercentage()) + ")");
                }
            }
        }
        
        System.out.println("\nMomentum Statistics:");
        System.out.println("  Total items: " + marketData.size());
        System.out.println("  Items with momentum: " + itemsWithMomentum);
        System.out.println("  Items with MODERATE_UP: " + itemsWithModerateUp);
        System.out.println("  Items with STRONG_UP: " + itemsWithStrongUp);
        
        assertTrue("All items should have momentum", itemsWithMomentum == marketData.size());
        assertTrue("Should have at least some items with positive momentum", 
                itemsWithModerateUp + itemsWithStrongUp > 0);
    }
}

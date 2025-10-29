package com.example.service;

import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Simple test to verify OSRS Wiki API integration
 */
public class OSRSWikiAPIServiceTest {
    
    private OSRSWikiAPIService apiService;
    
    @Before
    public void setUp() {
        apiService = new OSRSWikiAPIService();
    }
    
    @Test
    public void testFetchTradeableItems() throws Exception {
        System.out.println("=== Testing OSRS Wiki API - Fetch Tradeable Items ===");
        
        // Fetch all tradeable items from the API
        List<OSRSWikiAPIService.WikiItemMapping> items = apiService.fetchAllTradeableItems().get();
        
        assertNotNull("Items list should not be null", items);
        assertFalse("Items list should not be empty", items.isEmpty());
        assertTrue("Should have at least 1000 tradeable items", items.size() > 1000);
        
        System.out.println("Successfully fetched " + items.size() + " tradeable items");
        
        // Check first few items have valid data
        for (int i = 0; i < Math.min(5, items.size()); i++) {
            OSRSWikiAPIService.WikiItemMapping item = items.get(i);
            assertNotNull("Item should have a name", item.getName());
            assertTrue("Item should have valid ID", item.getId() > 0);
            assertTrue("Item should have GE limit > 0", item.getLimit() > 0);
            
            System.out.println(String.format("  %d. %s (ID: %d, Limit: %d)", 
                    i + 1, item.getName(), item.getId(), item.getLimit()));
        }
    }
    
    @Test
    public void testFetchLatestPrices() throws Exception {
        System.out.println("\n=== Testing OSRS Wiki API - Fetch Latest Prices ===");
        
        // Fetch price data from API
        Map<Integer, OSRSWikiAPIService.WikiPriceData> prices = apiService.fetchLatestPrices().get();
        
        assertNotNull("Prices map should not be null", prices);
        assertFalse("Prices map should not be empty", prices.isEmpty());
        assertTrue("Should have at least 1000 items with prices", prices.size() > 1000);
        
        System.out.println("Successfully fetched prices for " + prices.size() + " items");
        
        // Find and display first 10 items with valid buy/sell prices
        int count = 0;
        for (Map.Entry<Integer, OSRSWikiAPIService.WikiPriceData> entry : prices.entrySet()) {
            OSRSWikiAPIService.WikiPriceData priceData = entry.getValue();
            
            if (priceData.getHighPrice() > 0 && priceData.getLowPrice() > 0) {
                String itemName = apiService.getItemName(entry.getKey());
                long high = priceData.getHighPrice();
                long low = priceData.getLowPrice();
                int margin = priceData.getMargin();
                
                System.out.println(String.format("  %d. %s (ID: %d)", count + 1, itemName, entry.getKey()));
                System.out.println(String.format("      High: %,d gp | Low: %,d gp | Margin: %,d gp (%.2f%%)", 
                        high, low, margin, priceData.getMarginPercent()));
                
                assertTrue("High price should be positive", high > 0);
                assertTrue("Low price should be positive", low > 0);
                assertNotNull("Item should have a name", itemName);
                
                count++;
                if (count >= 10) break;
            }
        }
        
        assertTrue("Should have at least 10 items with valid prices", count >= 10);
    }
    
    @Test
    public void testPriceDataCalculations() throws Exception {
        System.out.println("\n=== Testing Price Data Calculations ===");
        
        Map<Integer, OSRSWikiAPIService.WikiPriceData> prices = apiService.fetchLatestPrices().get();
        
        // Find an item with both high and low prices
        OSRSWikiAPIService.WikiPriceData testItem = null;
        for (OSRSWikiAPIService.WikiPriceData price : prices.values()) {
            if (price.getHighPrice() > 0 && price.getLowPrice() > 0) {
                testItem = price;
                break;
            }
        }
        
        assertNotNull("Should find at least one item with valid prices", testItem);
        
        long high = testItem.getHighPrice();
        long low = testItem.getLowPrice();
        long avg = testItem.getAveragePrice();
        int margin = testItem.getMargin();
        
        System.out.println("Test Item Prices:");
        System.out.println("  High: " + high + " gp");
        System.out.println("  Low: " + low + " gp");
        System.out.println("  Average: " + avg + " gp");
        System.out.println("  Margin: " + margin + " gp");
        
        // Verify calculations
        assertTrue("Average should be between high and low", avg >= Math.min(high, low) && avg <= Math.max(high, low));
        assertEquals("Margin calculation should be correct", Math.abs(high - low), margin);
        assertTrue("Should have valid data", testItem.hasValidData());
    }
}

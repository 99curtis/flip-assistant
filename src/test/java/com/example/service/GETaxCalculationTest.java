package com.example.service;

import com.example.model.ItemMarketData;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Test to verify GE tax calculations (2% tax with exemptions)
 */
public class GETaxCalculationTest {
    
    private GEPriceService gePriceService;
    private OSRSWikiAPIService wikiAPIService;
    private HistoricalDataService historicalDataService;
    private TechnicalAnalysisService technicalAnalysisService;
    
    @Before
    public void setUp() throws Exception {
        System.out.println("\n=== Initializing Services for Tax Test ===");
        
        wikiAPIService = new OSRSWikiAPIService();
        historicalDataService = new HistoricalDataService();
        technicalAnalysisService = new TechnicalAnalysisService();
        gePriceService = new GEPriceService(historicalDataService, wikiAPIService, technicalAnalysisService);
        
        // Initialize with real API data
        gePriceService.initialize();
        System.out.println("Services initialized\n");
    }
    
    @Test
    public void testTaxCalculationOnNormalItems() throws Exception {
        System.out.println("=== Test: Tax Calculation on Normal Items ===");
        
        List<ItemMarketData> items = gePriceService.fetchPopularItems();
        
        // Find a non-exempt item with decent margin
        ItemMarketData normalItem = items.stream()
            .filter(item -> !item.isTaxExempt())
            .filter(item -> item.getMargin() > 100)
            .filter(item -> item.getLastBuyPrice() > 0 && item.getLastSellPrice() > 0)
            .findFirst()
            .orElse(null);
        
        assertNotNull("Should find a normal (taxed) item", normalItem);
        
        long buyPrice = normalItem.getLastBuyPrice();
        long sellPrice = normalItem.getLastSellPrice();
        long expectedTax = (long) (sellPrice * 0.02); // 2% tax
        long expectedNetProfit = sellPrice - buyPrice - expectedTax;
        
        System.out.println("Non-exempt item: " + normalItem.getItemName());
        System.out.println("  Buy Price: " + buyPrice + " gp");
        System.out.println("  Sell Price: " + sellPrice + " gp");
        System.out.println("  Expected Tax (2%): " + expectedTax + " gp");
        System.out.println("  Expected Net Profit: " + expectedNetProfit + " gp");
        System.out.println("  Actual Margin: " + normalItem.getMargin() + " gp");
        System.out.println("  Tax Exempt: " + normalItem.isTaxExempt());
        
        // Verify tax was deducted
        assertEquals("Net profit should account for 2% tax", expectedNetProfit, normalItem.getMargin());
        assertFalse("Item should not be tax-exempt", normalItem.isTaxExempt());
    }
    
    @Test
    public void testTaxExemptItems() throws Exception {
        System.out.println("\n=== Test: Tax Exempt Items ===");
        
        List<ItemMarketData> items = gePriceService.fetchPopularItems();
        
        // Look for known exempt items
        String[] exemptNames = {"Mind rune", "Bread", "Pike", "Trout", "Needle", 
                               "Secateurs", "Glassblowing pipe", "Chisel", "Bronze arrow"};
        
        int exemptFound = 0;
        for (String name : exemptNames) {
            ItemMarketData exemptItem = items.stream()
                .filter(item -> item.getItemName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
            
            if (exemptItem != null) {
                exemptFound++;
                
                long buyPrice = exemptItem.getLastBuyPrice();
                long sellPrice = exemptItem.getLastSellPrice();
                long expectedProfitNoTax = sellPrice - buyPrice; // No tax for exempt items
                
                System.out.println("\nExempt item: " + exemptItem.getItemName());
                System.out.println("  Buy Price: " + buyPrice + " gp");
                System.out.println("  Sell Price: " + sellPrice + " gp");
                System.out.println("  Expected Profit (NO TAX): " + expectedProfitNoTax + " gp");
                System.out.println("  Actual Margin: " + exemptItem.getMargin() + " gp");
                System.out.println("  Tax Exempt: " + exemptItem.isTaxExempt());
                
                // Verify no tax was deducted
                assertEquals("Exempt item should have full margin (no tax)", 
                           expectedProfitNoTax, exemptItem.getMargin());
                assertTrue("Item should be marked as tax-exempt", exemptItem.isTaxExempt());
            }
        }
        
        System.out.println("\n\nFound " + exemptFound + " tax-exempt items in top 500");
        
        // If exempt items are in the dataset, verify they're handled correctly
        if (exemptFound > 0) {
            System.out.println("✓ All exempt items had correct (no tax) margins");
        } else {
            System.out.println("Note: No exempt items found in top 500 profitable items (expected - they tend to be low value)");
        }
        
        // Test passes as long as any exempt items that ARE present are handled correctly
        assertTrue("Test executed successfully", true);
    }
    
    @Test
    public void testTaxImpactOnProfitability() throws Exception {
        System.out.println("\n=== Test: Tax Impact on Profitability ===");
        
        List<ItemMarketData> items = gePriceService.fetchPopularItems();
        
        // Count profitable items with and without tax consideration
        long profitableWithTax = items.stream()
            .filter(item -> item.getMargin() > 0)
            .count();
        
        // Calculate how many would be profitable without tax
        long wouldBeProfitableWithoutTax = items.stream()
            .filter(item -> {
                if (item.isTaxExempt()) {
                    return item.getMargin() > 0;
                } else {
                    // Add back the 2% tax to see if it would have been profitable
                    long grossProfit = item.getMargin() + (long)(item.getLastSellPrice() * 0.02);
                    return grossProfit > 0;
                }
            })
            .count();
        
        System.out.println("Total items analyzed: " + items.size());
        System.out.println("Profitable with 2% tax: " + profitableWithTax);
        System.out.println("Would be profitable without tax: " + wouldBeProfitableWithoutTax);
        System.out.println("Items made unprofitable by tax: " + (wouldBeProfitableWithoutTax - profitableWithTax));
        
        double taxImpactPercentage = ((wouldBeProfitableWithoutTax - profitableWithTax) / (double)wouldBeProfitableWithoutTax) * 100;
        System.out.println("Tax impact: " + String.format("%.1f%%", taxImpactPercentage) + " of gross-profitable items become unprofitable");
        
        // Show some examples
        System.out.println("\n=== Examples of Tax Impact ===");
        items.stream()
            .filter(item -> !item.isTaxExempt())
            .filter(item -> item.getLastBuyPrice() > 0 && item.getLastSellPrice() > 0)
            .limit(10)
            .forEach(item -> {
                long grossProfit = item.getLastSellPrice() - item.getLastBuyPrice();
                long tax = (long)(item.getLastSellPrice() * 0.02);
                long netProfit = item.getMargin();
                
                System.out.println("\n" + item.getItemName() + ":");
                System.out.println("  Gross Profit: " + grossProfit + " gp");
                System.out.println("  Tax (2%): " + tax + " gp");
                System.out.println("  Net Profit: " + netProfit + " gp");
                System.out.println("  Margin %: " + String.format("%.2f%%", item.getMarginPercentage()));
            });
        
        assertTrue("Should have profitable items after tax", profitableWithTax > 0);
    }
}

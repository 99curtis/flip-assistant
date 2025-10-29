package com.example.service;

import com.example.model.ItemMarketData;
import com.example.model.MarketMomentum;
import com.example.model.PricePoint;
import com.example.model.enums.MarketPhase;
import com.example.model.enums.TrendStrength;
import com.example.model.enums.VolumePattern;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Service for fetching and managing Grand Exchange price data
 * Integrates with OSRS Wiki API for real-time data
 */
@Slf4j
@Singleton
public class GEPriceService {
    
    // GE Tax rate (2% as of 2024)
    private static final double GE_TAX_RATE = 0.02;
    
    // Items exempt from GE convenience fee
    private static final Set<String> TAX_EXEMPT_ITEMS = new HashSet<>(Arrays.asList(
        // Bonds
        "Old school bond",
        // Energy potion
        "Energy potion(4)", "Energy potion(3)", "Energy potion(2)", "Energy potion(1)",
        // Low level combat consumables
        "Bronze arrow", "Bronze dart", "Iron arrow", "Iron dart", "Mind rune", 
        "Steel arrow", "Steel dart",
        // Low level food
        "Bass", "Bread", "Cake", "Cooked chicken", "Cooked meat", "Herring", 
        "Lobster", "Mackerel", "Meat pie", "Pike", "Salmon", "Shrimps", "Trout", "Tuna",
        // Teleport items
        "Ardougne teleport", "Camelot teleport", "Civitas illa fortis teleport", 
        "Falador teleport", "Games necklace(8)", "Kourend castle teleport", 
        "Lumbridge teleport", "Ring of dueling(8)", "Teleport to house", "Varrock teleport",
        // Tools
        "Chisel", "Gardening trowel", "Glassblowing pipe", "Hammer", "Needle", 
        "Pestle and mortar", "Rake", "Saw", "Secateurs", "Seed dibber", 
        "Shears", "Spade", "Watering can(0)"
    ));
    
    private final HistoricalDataService historicalDataService;
    private final OSRSWikiAPIService wikiAPIService;
    private final TechnicalAnalysisService technicalAnalysisService;
    
    // Cache for market data
    private final Map<Integer, ItemMarketData> priceCache = new HashMap<>();
    private Instant lastCacheUpdate = Instant.EPOCH;
    private static final long CACHE_DURATION_MS = 120_000; // 2 minutes
    
    // Dynamically loaded list of tradeable items
    private List<Integer> activeTradeableItems = new ArrayList<>();
    private boolean itemsInitialized = false;
    
    @Inject
    public GEPriceService(
            HistoricalDataService historicalDataService,
            OSRSWikiAPIService wikiAPIService,
            TechnicalAnalysisService technicalAnalysisService) {
        this.historicalDataService = historicalDataService;
        this.wikiAPIService = wikiAPIService;
        this.technicalAnalysisService = technicalAnalysisService;
    }
    
    /**
     * Initialize the service by loading tradeable items from Wiki API
     * Should be called on plugin startup
     */
    public void initialize() {
        if (!itemsInitialized) {
            initializeTradeableItems();
        }
    }
    
    /**
     * Initialize the list of tradeable items from Wiki API
     * This method blocks until initialization is complete
     */
    private void initializeTradeableItems() {
        log.info("Initializing tradeable items from OSRS Wiki API...");
        
        try {
            // First fetch all tradeable items (blocks until complete)
            List<OSRSWikiAPIService.WikiItemMapping> mappings = wikiAPIService.fetchAllTradeableItems().get();
            
            if (mappings.isEmpty()) {
                log.warn("No tradeable items fetched from Wiki API");
                itemsInitialized = false;
                return;
            }
            
            // Then fetch latest prices to find actively traded items (blocks until complete)
            Map<Integer, OSRSWikiAPIService.WikiPriceData> prices = wikiAPIService.fetchLatestPrices().get();
            
            activeTradeableItems = prices.keySet().stream()
                    .filter(itemId -> prices.get(itemId).hasValidData())
                    .sorted((a, b) -> {
                        // Sort by trading activity (most recent updates first)
                        OSRSWikiAPIService.WikiPriceData priceA = prices.get(a);
                        OSRSWikiAPIService.WikiPriceData priceB = prices.get(b);
                        long latestA = Math.max(priceA.getHighTime(), priceA.getLowTime());
                        long latestB = Math.max(priceB.getHighTime(), priceB.getLowTime());
                        return Long.compare(latestB, latestA);
                    })
                    .collect(Collectors.toList());
            
            itemsInitialized = true;
            log.info("Initialized {} actively traded items from Wiki API", activeTradeableItems.size());
            
        } catch (Exception ex) {
            log.error("Failed to initialize tradeable items", ex);
            itemsInitialized = false;
        }
    }
    
    /**
     * Fetch market data for all popular items
     */
    public List<ItemMarketData> fetchPopularItems() {
        // Ensure items are initialized (but don't re-initialize if already done)
        if (!itemsInitialized) {
            log.warn("Items not initialized yet, call initialize() on plugin startup");
            return new ArrayList<>();
        }
        
        if (activeTradeableItems.isEmpty()) {
            log.warn("No actively traded items available");
            return new ArrayList<>();
        }
        
        log.debug("Fetching market data for {} actively traded items", activeTradeableItems.size());
        
        // Check cache first
        if (isCacheValid() && !priceCache.isEmpty()) {
            log.debug("Returning cached market data ({} items)", priceCache.size());
            return new ArrayList<>(priceCache.values());
        }
        
        // Fetch latest prices from Wiki API
        try {
            Map<Integer, OSRSWikiAPIService.WikiPriceData> wikiPrices = 
                    wikiAPIService.fetchLatestPrices().get();
            
            // Fetch real volume data from hourly endpoint
            Map<Integer, OSRSWikiAPIService.VolumeData> volumeData = 
                    wikiAPIService.fetchHourlyVolumes().get();
            
            log.debug("Fetched {} items with volume data", volumeData.size());
            
            // First pass: convert all items with valid price data to quickly calculate profitability
            List<ItemMarketData> allMarketData = new ArrayList<>();
            
            for (int itemId : activeTradeableItems) {
                try {
                    OSRSWikiAPIService.WikiPriceData wikiPrice = wikiPrices.get(itemId);
                    
                    if (wikiPrice == null || !wikiPrice.hasValidData()) {
                        continue;
                    }
                    
                    // Get real volume if available, otherwise estimate
                    OSRSWikiAPIService.VolumeData volume = volumeData.get(itemId);
                    
                    ItemMarketData data = convertWikiPriceToMarketData(itemId, wikiPrice, volume);
                    
                    if (data != null) {
                        allMarketData.add(data);
                    }
                    
                } catch (Exception e) {
                    log.warn("Failed to process price for item {}: {}", itemId, e.getMessage());
                }
            }
            
            // Sort by profitability score (combination of margin % and absolute profit)
            // Formula: score = (marginPercentage * 0.4) + (margin * 0.0001) + (volume_factor * 0.2)
            // This balances percentage returns, absolute profit, and liquidity
            allMarketData.sort((a, b) -> {
                double scoreA = calculateProfitabilityScore(a);
                double scoreB = calculateProfitabilityScore(b);
                return Double.compare(scoreB, scoreA); // Descending order
            });
            
            // Take top items by profitability, cache all for reference
            List<ItemMarketData> topProfitableItems = allMarketData.stream()
                    .limit(500)
                    .collect(Collectors.toList());
            
            // Cache all processed items for later lookup
            allMarketData.forEach(data -> priceCache.put(data.getItemId(), data));
            
            lastCacheUpdate = Instant.now();
            log.info("Fetched market data for {} items from Wiki API, returning top 500 by profitability", 
                    allMarketData.size());
            
            return topProfitableItems;
            
        } catch (Exception e) {
            log.error("Failed to fetch popular items from Wiki API", e);
            // Return cached data if available
            return new ArrayList<>(priceCache.values());
        }
    }
    
    /**
     * Calculate profitability score for ranking items
     * Considers margin percentage, absolute profit, GE limit, and momentum
     * Heavily penalizes unrealistic margins to filter price anomalies
     */
    private double calculateProfitabilityScore(ItemMarketData item) {
        // Skip items with negative margins or invalid GE limits
        if (item.getMargin() <= 0 || item.getGeLimit() <= 0) {
            return -1000.0; // Push to bottom
        }
        
        // CRITICAL: Heavily penalize low-volume items (dead items with no trading activity)
        // These are price anomalies and not realistic flipping opportunities
        long volume = item.getVolume();
        if (volume < 100) {
            return -800.0; // Almost certainly stale/manipulated prices
        } else if (volume < 1000) {
            return -600.0; // Very low volume, unreliable
        }
        
        // Filter out unrealistic price anomalies (likely stale/bad data)
        // Items with >200% margin are usually not actively traded
        if (item.getMarginPercentage() > 200.0) {
            return -400.0; // Deprioritize high-margin low-volume items
        }
        
        // Penalty for very low-price items (< 100 gp) - often have stale prices
        double pricePenalty = 1.0;
        if (item.getLastBuyPrice() < 100) {
            pricePenalty = 0.3; // 70% penalty
        } else if (item.getLastBuyPrice() < 1000) {
            pricePenalty = 0.7; // 30% penalty
        }
        
        // Base score from margin percentage (capped at 50% for realism)
        double effectiveMargin = Math.min(item.getMarginPercentage(), 50.0);
        double marginScore = effectiveMargin * 4.0;
        
        // Absolute profit score (scaled, capped at reasonable values)
        double cappedProfit = Math.min(item.getMargin(), 50000); // Cap at 50k
        double profitScore = cappedProfit * 0.0002;
        
        // GE limit score - higher limits mean more profit potential per 4 hours
        double limitScore = Math.min(item.getGeLimit(), 10000) * 0.002;
        
        // Volume/liquidity score - prioritize items that actually trade
        double volumeScore = 0.0;
        if (volume >= 100000) {
            volumeScore = 15.0; // Extremely high liquidity
        } else if (volume >= 50000) {
            volumeScore = 12.0; // Very high liquidity
        } else if (volume >= 25000) {
            volumeScore = 9.0;  // High liquidity
        } else if (volume >= 10000) {
            volumeScore = 7.0;  // Medium-high liquidity
        } else if (volume >= 5000) {
            volumeScore = 5.0;  // Medium liquidity
        } else if (volume >= 2500) {
            volumeScore = 3.0;  // Low-medium liquidity
        } else if (volume >= 1000) {
            volumeScore = 1.0;  // Low liquidity (minimum acceptable)
        } else {
            volumeScore = 0.0;  // Too low (filtered above)
        }
        
        // Momentum score - prioritize items with positive momentum
        double momentumScore = 0.0;
        if (item.getMomentum() != null) {
            TrendStrength strength = item.getMomentum().getStrength();
            switch (strength) {
                case STRONG_UP:
                    momentumScore = 8.0;
                    break;
                case MODERATE_UP:
                    momentumScore = 5.0;
                    break;
                case NEUTRAL:
                    momentumScore = 2.0;
                    break;
                default:
                    momentumScore = 0.0;
            }
        }
        
        // Combined score with weights, adjusted by price penalty
        double rawScore = (marginScore * 0.25)      // 25% weight on margin %
                        + (profitScore * 0.20)      // 20% weight on absolute profit
                        + (limitScore * 0.15)       // 15% weight on GE limit
                        + (volumeScore * 0.30)      // 30% weight on liquidity (CRITICAL)
                        + (momentumScore * 0.10);   // 10% weight on momentum
        
        return rawScore * pricePenalty;
    }

    
    /**
     * Fetch market data for a specific item
     */
    public ItemMarketData fetchItemPrice(int itemId) {
        try {
            // Fetch from Wiki API
            OSRSWikiAPIService.WikiPriceData wikiPrice = wikiAPIService.fetchItemPrice(itemId).get();
            
            if (wikiPrice == null || !wikiPrice.hasValidData()) {
                log.warn("No valid price data for item {} from Wiki API", itemId);
                return null;
            }
            
            // For single item fetch, we don't have volume data cached, so pass null
            return convertWikiPriceToMarketData(itemId, wikiPrice, null);
            
        } catch (Exception e) {
            log.error("Error fetching price for item {}", itemId, e);
            return null;
        }
    }
    
    /**
     * Convert Wiki API price data to ItemMarketData
     */
    private ItemMarketData convertWikiPriceToMarketData(int itemId, OSRSWikiAPIService.WikiPriceData wikiPrice, 
                                                         OSRSWikiAPIService.VolumeData volumeData) {
        try {
            String itemName = wikiAPIService.getItemName(itemId);
            int geLimit = wikiAPIService.getGELimit(itemId);
            
            // Wiki API mapping for GE flipping:
            // "low" = instant buy price (what YOU pay to buy an item)
            // "high" = instant sell price (what YOU receive when selling an item)
            // Your profit margin = high - low (what you get minus what you paid)
            long buyPrice = wikiPrice.getLowPrice() > 0 ? wikiPrice.getLowPrice() : wikiPrice.getHighPrice();
            long sellPrice = wikiPrice.getHighPrice() > 0 ? wikiPrice.getHighPrice() : wikiPrice.getLowPrice();
            
            // Check if item is tax-exempt
            boolean isTaxExempt = TAX_EXEMPT_ITEMS.contains(itemName);
            
            // Calculate margin with GE tax (2% on non-exempt items)
            // Tax is applied to sell price: netProfit = (sellPrice - tax) - buyPrice
            long taxAmount = isTaxExempt ? 0 : (long) (sellPrice * GE_TAX_RATE);
            int margin = (int) (sellPrice - buyPrice - taxAmount);
            double marginPercentage = buyPrice > 0 ? ((double) margin / buyPrice) * 100 : 0;
            
            // Get historical data
            List<PricePoint> priceHistory = historicalDataService.getHistoricalData(itemId, 
                    java.time.Duration.ofHours(24));
            
            // Use real volume if available, otherwise estimate from timestamps
            long volume;
            if (volumeData != null && volumeData.getTotalVolume() > 0) {
                volume = volumeData.getTotalVolume();
            } else {
                volume = estimateVolumeFromTimestamps(wikiPrice);
            }
            
            // Calculate momentum from price history if available
            MarketMomentum momentum = null;
            if (priceHistory != null && priceHistory.size() >= 2) {
                double momentumValue = technicalAnalysisService.calculateMomentum(priceHistory);
                
                // Create basic MarketMomentum object
                TrendStrength strength;
                if (momentumValue > 5.0) {
                    strength = TrendStrength.STRONG_UP;
                } else if (momentumValue > 2.0) {
                    strength = TrendStrength.MODERATE_UP;
                } else if (momentumValue < -5.0) {
                    strength = TrendStrength.STRONG_DOWN;
                } else if (momentumValue < -2.0) {
                    strength = TrendStrength.MODERATE_DOWN;
                } else {
                    strength = TrendStrength.NEUTRAL;
                }
                
                momentum = MarketMomentum.builder()
                        .momentum(momentumValue)
                        .strength(strength)
                        .acceleration(0.0)
                        .volumePattern(VolumePattern.STABLE)
                        .phase(momentumValue > 0 ? MarketPhase.ACCUMULATION : MarketPhase.DISTRIBUTION)
                        .volatility(0.0)
                        .reversalLikely(false)
                        .lastUpdated(Instant.now())
                        .build();
            } else {
                // Create default momentum for items without history based on current metrics
                // Use margin percentage as a basic momentum indicator
                double estimatedMomentum = marginPercentage / 5.0;  // Scale margin% to momentum
                TrendStrength strength;
                if (marginPercentage > 15) {
                    strength = TrendStrength.STRONG_UP;
                } else if (marginPercentage > 5) {
                    strength = TrendStrength.MODERATE_UP;
                } else {
                    strength = TrendStrength.NEUTRAL;
                }
                
                momentum = MarketMomentum.builder()
                        .momentum(estimatedMomentum)
                        .strength(strength)
                        .acceleration(0.0)
                        .volumePattern(VolumePattern.STABLE)
                        .phase(MarketPhase.ACCUMULATION)
                        .volatility(0.0)
                        .reversalLikely(false)
                        .lastUpdated(Instant.now())
                        .build();
            }
            
            // Convert Unix timestamps to Instant objects
            Instant lastBuyTime = wikiPrice.getLowTime() > 0 
                    ? Instant.ofEpochSecond(wikiPrice.getLowTime()) 
                    : Instant.now();
            Instant lastSellTime = wikiPrice.getHighTime() > 0 
                    ? Instant.ofEpochSecond(wikiPrice.getHighTime()) 
                    : Instant.now();
            
            ItemMarketData marketData = ItemMarketData.builder()
                    .itemId(itemId)
                    .itemName(itemName)
                    .lastBuyPrice(buyPrice)
                    .lastSellPrice(sellPrice)
                    .lastBuyTime(lastBuyTime)
                    .lastSellTime(lastSellTime)
                    .margin(margin)
                    .marginPercentage(marginPercentage)
                    .taxExempt(isTaxExempt)
                    .volume(volume)
                    .geLimit(geLimit)
                    .lastUpdated(Instant.now())
                    .priceHistory(priceHistory)
                    .momentum(momentum)
                    .build();
            
            // Store price point in historical data
            PricePoint pricePoint = PricePoint.builder()
                    .timestamp(Instant.now())
                    .buyPrice(buyPrice)
                    .sellPrice(sellPrice)
                    .volume(volume)
                    .build();
            
            historicalDataService.storePricePoint(itemId, pricePoint);
            
            return marketData;
            
        } catch (Exception e) {
            log.error("Error converting Wiki price data for item {}", itemId, e);
            return null;
        }
    }
    
    /**
     * Fetch market data for multiple items in bulk
     */
    public CompletableFuture<List<ItemMarketData>> fetchBulkPrices(List<Integer> itemIds) {
        return CompletableFuture.supplyAsync(() -> {
            return itemIds.stream()
                    .map(this::fetchItemPrice)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        });
    }
    
    /**
     * Get latest cached price for an item
     */
    public ItemMarketData getLatestPrice(int itemId) {
        ItemMarketData cached = priceCache.get(itemId);
        
        if (cached != null && isCacheValid()) {
            return cached;
        }
        
        // Cache miss or expired, fetch new data
        return fetchItemPrice(itemId);
    }
    
    /**
     * Detect if there's been a significant price spike
     */
    public boolean detectPriceSpike(int itemId) {
        List<PricePoint> history = historicalDataService.getHistoricalData(itemId, 
                java.time.Duration.ofHours(1));
        
        if (history.size() < 2) {
            return false;
        }
        
        PricePoint latest = history.get(history.size() - 1);
        PricePoint previous = history.get(history.size() - 2);
        
        double priceChange = ((double) (latest.getSellPrice() - previous.getSellPrice()) / 
                previous.getSellPrice()) * 100;
        
        return priceChange > 10.0; // 10% spike threshold
    }
    
    /**
     * Detect if there's been a significant price crash
     */
    public boolean detectPriceCrash(int itemId) {
        List<PricePoint> history = historicalDataService.getHistoricalData(itemId, 
                java.time.Duration.ofHours(1));
        
        if (history.size() < 2) {
            return false;
        }
        
        PricePoint latest = history.get(history.size() - 1);
        PricePoint previous = history.get(history.size() - 2);
        
        double priceChange = ((double) (latest.getBuyPrice() - previous.getBuyPrice()) / 
                previous.getBuyPrice()) * 100;
        
        return priceChange < -10.0; // 10% crash threshold
    }
    
    /**
     * Calculate price velocity (rate of change)
     */
    public double calculatePriceVelocity(int itemId) {
        List<PricePoint> history = historicalDataService.getHistoricalData(itemId, 
                java.time.Duration.ofHours(6));
        
        if (history.size() < 2) {
            return 0.0;
        }
        
        PricePoint first = history.get(0);
        PricePoint last = history.get(history.size() - 1);
        
        long priceChange = last.getSellPrice() - first.getSellPrice();
        long timeChange = java.time.Duration.between(first.getTimestamp(), last.getTimestamp()).toHours();
        
        if (timeChange == 0) {
            return 0.0;
        }
        
        return (double) priceChange / timeChange; // GP per hour
    }
    
    /**
     * Update the price cache
     */
    public void updatePriceCache() {
        log.debug("Updating price cache from Wiki API");
        lastCacheUpdate = Instant.EPOCH;
        fetchPopularItems();
    }
    
    /**
     * Clear the price cache
     */
    public void clearCache() {
        priceCache.clear();
        lastCacheUpdate = Instant.EPOCH;
        log.debug("Price cache cleared");
    }
    
    /**
     * Get all cached items
     */
    public List<ItemMarketData> getCachedItems() {
        return new ArrayList<>(priceCache.values());
    }
    
    /**
     * Check if cache is still valid
     */
    private boolean isCacheValid() {
        long timeSinceUpdate = Instant.now().toEpochMilli() - lastCacheUpdate.toEpochMilli();
        return timeSinceUpdate < CACHE_DURATION_MS;
    }
    
    /**
     * Estimate volume from Wiki API timestamp data
     * More recent updates = higher trading volume
     */
    private long estimateVolumeFromTimestamps(OSRSWikiAPIService.WikiPriceData wikiPrice) {
        long now = System.currentTimeMillis();
        long latestUpdate = Math.max(wikiPrice.getHighTime(), wikiPrice.getLowTime());
        long timeSinceUpdate = now - latestUpdate;
        
        // Calculate price spread as percentage (tighter spread = more activity)
        long highPrice = wikiPrice.getHighPrice();
        long lowPrice = wikiPrice.getLowPrice();
        double spreadPercentage = lowPrice > 0 ? ((double)(highPrice - lowPrice) / lowPrice) * 100 : 100;
        
        // Base volume from timestamp freshness
        long baseVolume;
        if (timeSinceUpdate < 300_000) { // < 5 minutes
            baseVolume = 100_000; // Very high volume
        } else if (timeSinceUpdate < 1800_000) { // < 30 minutes
            baseVolume = 50_000; // High volume
        } else if (timeSinceUpdate < 3600_000) { // < 1 hour
            baseVolume = 25_000; // Medium volume
        } else if (timeSinceUpdate < 7200_000) { // < 2 hours
            baseVolume = 10_000; // Low volume
        } else if (timeSinceUpdate < 14400_000) { // < 4 hours
            baseVolume = 5_000; // Very low volume
        } else {
            baseVolume = 1_000; // Stale data
        }
        
        // Adjust based on price spread (tight spread = more trading)
        double spreadMultiplier;
        if (spreadPercentage < 1.0) { // < 1% spread
            spreadMultiplier = 2.0; // Very tight, probably active
        } else if (spreadPercentage < 5.0) { // < 5% spread
            spreadMultiplier = 1.5; // Tight spread
        } else if (spreadPercentage < 10.0) { // < 10% spread
            spreadMultiplier = 1.0; // Normal
        } else if (spreadPercentage < 50.0) { // < 50% spread
            spreadMultiplier = 0.6; // Wide spread, less active
        } else {
            spreadMultiplier = 0.3; // Very wide, probably inactive/manipulated
        }
        
        return (long)(baseVolume * spreadMultiplier);
    }
    
    /**
     * Add custom items to monitor
     */
    public void addItemToMonitor(int itemId) {
        if (!activeTradeableItems.contains(itemId)) {
            activeTradeableItems.add(itemId);
            log.info("Added item {} to monitoring list", itemId);
        }
    }
    
    /**
     * Get list of monitored item IDs
     */
    public List<Integer> getMonitoredItems() {
        return new ArrayList<>(activeTradeableItems);
    }
    
    /**
     * Refresh item list from Wiki API
     */
    public void refreshItemList() {
        log.info("Refreshing item list from Wiki API");
        itemsInitialized = false;
        activeTradeableItems.clear();
        priceCache.clear();
        wikiAPIService.refreshMappings();
        wikiAPIService.refreshPriceCache();
        initializeTradeableItems();
    }
}


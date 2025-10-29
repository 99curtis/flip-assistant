package com.example.service;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import net.runelite.http.api.RuneLiteAPI;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for fetching real-time price data from OSRS Wiki API
 * Documentation: https://oldschool.runescape.wiki/w/RuneScape:Real-time_Prices
 */
@Slf4j
@Singleton
public class OSRSWikiAPIService {
    
    private static final String LATEST_PRICES_URL = "https://prices.runescape.wiki/api/v1/osrs/latest";
    private static final String MAPPING_URL = "https://prices.runescape.wiki/api/v1/osrs/mapping";
    private static final String HOURLY_VOLUME_URL = "https://prices.runescape.wiki/api/v1/osrs/1h";
    private static final String USER_AGENT = "RuneLite GE Trading Assistant Plugin - @github.com/99curtis/ge-tracker";
    
    private final Gson gson = RuneLiteAPI.GSON;
    
    // Cache for item mappings (ID -> Name)
    private final Map<Integer, WikiItemMapping> itemMappings = new ConcurrentHashMap<>();
    private Instant lastMappingUpdate = Instant.EPOCH;
    private static final long MAPPING_CACHE_DURATION_MS = 86400_000; // 24 hours
    
    // Cache for latest prices
    private final Map<Integer, WikiPriceData> priceCache = new ConcurrentHashMap<>();
    private Instant lastPriceUpdate = Instant.EPOCH;
    private static final long PRICE_CACHE_DURATION_MS = 120_000; // 2 minutes
    
    @Inject
    public OSRSWikiAPIService() {
        log.info("OSRSWikiAPIService initialized");
    }
    
    /**
     * Fetch all tradeable items from OSRS Wiki
     * This gives us the complete list of items dynamically
     */
    public CompletableFuture<List<WikiItemMapping>> fetchAllTradeableItems() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Check cache first
                if (!itemMappings.isEmpty() && 
                    System.currentTimeMillis() - lastMappingUpdate.toEpochMilli() < MAPPING_CACHE_DURATION_MS) {
                    log.debug("Using cached item mappings ({} items)", itemMappings.size());
                    return new ArrayList<>(itemMappings.values());
                }
                
                log.info("Fetching item mappings from OSRS Wiki API...");
                HttpURLConnection conn = createConnection(MAPPING_URL);
                
                try (InputStreamReader reader = new InputStreamReader(conn.getInputStream())) {
                    WikiItemMapping[] mappings = gson.fromJson(reader, WikiItemMapping[].class);
                    
                    itemMappings.clear();
                    List<WikiItemMapping> tradeableItems = new ArrayList<>();
                    
                    for (WikiItemMapping mapping : mappings) {
                        // Only include items that are members items or F2P and have reasonable limits
                        if (mapping.isTradeableOnGE()) {
                            itemMappings.put(mapping.getId(), mapping);
                            tradeableItems.add(mapping);
                        }
                    }
                    
                    lastMappingUpdate = Instant.now();
                    log.info("Fetched {} tradeable items from Wiki API", tradeableItems.size());
                    return tradeableItems;
                    
                } finally {
                    conn.disconnect();
                }
                
            } catch (Exception e) {
                log.error("Failed to fetch item mappings from Wiki API", e);
                return new ArrayList<>(itemMappings.values()); // Return cached data on error
            }
        });
    }
    
    /**
     * Fetch latest prices for all items from OSRS Wiki
     */
    public CompletableFuture<Map<Integer, WikiPriceData>> fetchLatestPrices() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Check cache first
                if (!priceCache.isEmpty() && 
                    System.currentTimeMillis() - lastPriceUpdate.toEpochMilli() < PRICE_CACHE_DURATION_MS) {
                    log.debug("Using cached price data ({} items)", priceCache.size());
                    return new HashMap<>(priceCache);
                }
                
                log.info("Fetching latest prices from OSRS Wiki API...");
                HttpURLConnection conn = createConnection(LATEST_PRICES_URL);
                
                try (InputStreamReader reader = new InputStreamReader(conn.getInputStream())) {
                    JsonObject response = new JsonParser().parse(reader).getAsJsonObject();
                    JsonObject data = response.getAsJsonObject("data");
                    
                    priceCache.clear();
                    int priceCount = 0;
                    
                    for (String itemId : data.keySet()) {
                        try {
                            int id = Integer.parseInt(itemId);
                            JsonObject priceInfo = data.getAsJsonObject(itemId);
                            
                            WikiPriceData priceData = new WikiPriceData();
                            priceData.setItemId(id);
                            
                            if (priceInfo.has("high") && !priceInfo.get("high").isJsonNull()) {
                                priceData.setHighPrice(priceInfo.get("high").getAsLong());
                            }
                            if (priceInfo.has("low") && !priceInfo.get("low").isJsonNull()) {
                                priceData.setLowPrice(priceInfo.get("low").getAsLong());
                            }
                            if (priceInfo.has("highTime") && !priceInfo.get("highTime").isJsonNull()) {
                                priceData.setHighTime(priceInfo.get("highTime").getAsLong());
                            }
                            if (priceInfo.has("lowTime") && !priceInfo.get("lowTime").isJsonNull()) {
                                priceData.setLowTime(priceInfo.get("lowTime").getAsLong());
                            }
                            
                            // Only cache if we have valid price data
                            if (priceData.getHighPrice() > 0 || priceData.getLowPrice() > 0) {
                                priceCache.put(id, priceData);
                                priceCount++;
                            }
                            
                        } catch (NumberFormatException e) {
                            log.warn("Invalid item ID in price data: {}", itemId);
                        }
                    }
                    
                    lastPriceUpdate = Instant.now();
                    log.info("Fetched prices for {} items from Wiki API", priceCount);
                    return new HashMap<>(priceCache);
                    
                } finally {
                    conn.disconnect();
                }
                
            } catch (Exception e) {
                log.error("Failed to fetch latest prices from Wiki API", e);
                return new HashMap<>(priceCache); // Return cached data on error
            }
        });
    }
    
    /**
     * Fetch price data for a specific item
     */
    public CompletableFuture<WikiPriceData> fetchItemPrice(int itemId) {
        return CompletableFuture.supplyAsync(() -> {
            // Check cache first
            if (priceCache.containsKey(itemId) &&
                System.currentTimeMillis() - lastPriceUpdate.toEpochMilli() < PRICE_CACHE_DURATION_MS) {
                return priceCache.get(itemId);
            }
            
            // Fetch all prices (more efficient than individual requests)
            try {
                Map<Integer, WikiPriceData> prices = fetchLatestPrices().get();
                return prices.get(itemId);
            } catch (Exception e) {
                log.error("Failed to fetch price for item {}", itemId, e);
                return priceCache.getOrDefault(itemId, null);
            }
        });
    }
    
    /**
     * Get item name by ID
     */
    public String getItemName(int itemId) {
        WikiItemMapping mapping = itemMappings.get(itemId);
        return mapping != null ? mapping.getName() : "Unknown Item";
    }
    
    /**
     * Get GE limit for an item
     */
    public int getGELimit(int itemId) {
        WikiItemMapping mapping = itemMappings.get(itemId);
        return mapping != null ? mapping.getLimit() : 0;
    }
    
    /**
     * Check if item is members-only
     */
    public boolean isMembers(int itemId) {
        WikiItemMapping mapping = itemMappings.get(itemId);
        return mapping == null || mapping.isMembers(); // Default to members if unknown
    }
    
    /**
     * Get all popular/high-volume items
     * These are items with recent price updates (actively traded)
     */
    public List<Integer> getActivelyTradedItems() {
        long now = System.currentTimeMillis();
        long oneHourAgo = now - 3600_000;
        
        return priceCache.entrySet().stream()
                .filter(entry -> {
                    WikiPriceData price = entry.getValue();
                    // Item is actively traded if it has recent price updates
                    return (price.getHighTime() > oneHourAgo || price.getLowTime() > oneHourAgo);
                })
                .map(Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toList());
    }
    
    /**
     * Fetch hourly trading volume data from OSRS Wiki API
     * Returns map of itemId -> VolumeData with actual trade volumes
     */
    public CompletableFuture<Map<Integer, VolumeData>> fetchHourlyVolumes() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.debug("Fetching hourly volume data from OSRS Wiki API...");
                
                HttpURLConnection conn = (HttpURLConnection) new URL(HOURLY_VOLUME_URL).openConnection();
                conn.setRequestProperty("User-Agent", USER_AGENT);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                
                try (InputStreamReader reader = new InputStreamReader(conn.getInputStream())) {
                    JsonObject response = new JsonParser().parse(reader).getAsJsonObject();
                    JsonObject data = response.getAsJsonObject("data");
                    
                    Map<Integer, VolumeData> volumes = new HashMap<>();
                    
                    for (String itemIdStr : data.keySet()) {
                        try {
                            int itemId = Integer.parseInt(itemIdStr);
                            JsonObject itemData = data.getAsJsonObject(itemIdStr);
                            
                            long highVolume = itemData.has("highPriceVolume") && !itemData.get("highPriceVolume").isJsonNull()
                                    ? itemData.get("highPriceVolume").getAsLong() : 0;
                            long lowVolume = itemData.has("lowPriceVolume") && !itemData.get("lowPriceVolume").isJsonNull()
                                    ? itemData.get("lowPriceVolume").getAsLong() : 0;
                            
                            VolumeData volumeData = new VolumeData();
                            volumeData.setItemId(itemId);
                            volumeData.setHighPriceVolume(highVolume);
                            volumeData.setLowPriceVolume(lowVolume);
                            volumeData.setTotalVolume(highVolume + lowVolume);
                            
                            volumes.put(itemId, volumeData);
                            
                        } catch (NumberFormatException e) {
                            log.warn("Invalid item ID in volume data: {}", itemIdStr);
                        }
                    }
                    
                    log.info("Fetched volume data for {} items from Wiki API", volumes.size());
                    return volumes;
                }
                
            } catch (IOException e) {
                log.error("Failed to fetch hourly volumes from Wiki API", e);
                return new HashMap<>();
            }
        });
    }
    
    /**
     * Force refresh of price cache
     */
    public void refreshPriceCache() {
        lastPriceUpdate = Instant.EPOCH;
        log.debug("Price cache invalidated, will refresh on next request");
    }
    
    /**
     * Force refresh of item mappings
     */
    public void refreshMappings() {
        lastMappingUpdate = Instant.EPOCH;
        log.debug("Item mappings invalidated, will refresh on next request");
    }
    
    /**
     * Create HTTP connection with proper headers
     */
    private HttpURLConnection createConnection(String urlString) throws IOException {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "application/json");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        return conn;
    }
    
    /**
     * Data model for Wiki item mapping
     */
    @Data
    public static class WikiItemMapping {
        private int id;
        private String name;
        private int limit;
        private boolean members;
        private String icon;
        
        public boolean isTradeableOnGE() {
            // Items with a limit > 0 are tradeable on GE
            return limit > 0;
        }
    }
    
    /**
     * Data model for Wiki price data
     */
    @Data
    public static class WikiPriceData {
        private int itemId;
        private long highPrice;    // Instant sell price
        private long lowPrice;     // Instant buy price
        private long highTime;     // Timestamp of last high price update
        private long lowTime;      // Timestamp of last low price update
        
        public boolean hasValidData() {
            return highPrice > 0 || lowPrice > 0;
        }
        
        public long getAveragePrice() {
            if (highPrice > 0 && lowPrice > 0) {
                return (highPrice + lowPrice) / 2;
            }
            return Math.max(highPrice, lowPrice);
        }
        
        public int getMargin() {
            if (highPrice > 0 && lowPrice > 0) {
                return (int) (highPrice - lowPrice);
            }
            return 0;
        }
        
        public double getMarginPercent() {
            if (lowPrice > 0 && highPrice > lowPrice) {
                return ((double) (highPrice - lowPrice) / lowPrice) * 100.0;
            }
            return 0.0;
        }
    }
    
    /**
     * Data model for hourly volume data from Wiki API
     */
    @Data
    public static class VolumeData {
        private int itemId;
        private long highPriceVolume;  // Number of items sold at high price (instant sell)
        private long lowPriceVolume;   // Number of items bought at low price (instant buy)
        private long totalVolume;      // Total trading volume (high + low)
        
        /**
         * Get estimated liquidity score (0-100)
         * Based on total hourly volume
         */
        public int getLiquidityScore() {
            if (totalVolume >= 100000) return 100;
            if (totalVolume >= 50000) return 90;
            if (totalVolume >= 25000) return 75;
            if (totalVolume >= 10000) return 60;
            if (totalVolume >= 5000) return 45;
            if (totalVolume >= 1000) return 30;
            if (totalVolume >= 500) return 15;
            return 5;
        }
    }
}

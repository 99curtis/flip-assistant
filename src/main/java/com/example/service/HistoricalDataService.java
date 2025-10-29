package com.example.service;

import com.example.model.PricePoint;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Service for storing and retrieving historical price data
 * Uses in-memory storage for quick access
 */
@Slf4j
@Singleton
public class HistoricalDataService {
    
    // In-memory cache for quick access
    private final Map<Integer, List<PricePoint>> priceHistoryCache = new ConcurrentHashMap<>();
    
    // Retention period for historical data
    private static final Duration RETENTION_PERIOD = Duration.ofDays(7);
    private static final int MAX_POINTS_PER_ITEM = 1000;
    
    @Inject
    public HistoricalDataService() {
    }
    
    /**
     * Store a price point for an item
     */
    public void storePricePoint(int itemId, PricePoint pricePoint) {
        // Add to cache
        priceHistoryCache.computeIfAbsent(itemId, k -> new ArrayList<>()).add(pricePoint);
        
        // Trim cache if too large
        List<PricePoint> history = priceHistoryCache.get(itemId);
        if (history.size() > MAX_POINTS_PER_ITEM) {
            // Remove oldest entries
            history.subList(0, history.size() - MAX_POINTS_PER_ITEM).clear();
        }
        
        log.trace("Stored price point for item {}: buy={}, sell={}", 
                itemId, pricePoint.getBuyPrice(), pricePoint.getSellPrice());
    }
    
    /**
     * Get historical data for an item within a time period
     */
    public List<PricePoint> getHistoricalData(int itemId, Duration period) {
        List<PricePoint> history = priceHistoryCache.get(itemId);
        
        if (history == null || history.isEmpty()) {
            return Collections.emptyList();
        }
        
        Instant cutoff = Instant.now().minus(period);
        
        return history.stream()
                .filter(point -> point.getTimestamp().isAfter(cutoff))
                .collect(Collectors.toList());
    }
    
    /**
     * Get all historical data for an item
     */
    public List<PricePoint> getAllHistoricalData(int itemId) {
        List<PricePoint> history = priceHistoryCache.get(itemId);
        return history != null ? new ArrayList<>(history) : Collections.emptyList();
    }
    
    /**
     * Clean old data beyond retention period
     */
    public void cleanOldData(Duration retention) {
        Instant cutoff = Instant.now().minus(retention);
        int totalCleaned = 0;
        
        for (Map.Entry<Integer, List<PricePoint>> entry : priceHistoryCache.entrySet()) {
            List<PricePoint> history = entry.getValue();
            int originalSize = history.size();
            
            history.removeIf(point -> point.getTimestamp().isBefore(cutoff));
            
            int cleaned = originalSize - history.size();
            totalCleaned += cleaned;
        }
        
        if (totalCleaned > 0) {
            log.info("Cleaned {} old price points from cache", totalCleaned);
        }
    }
    
    /**
     * Clean old data using default retention period
     */
    public void cleanOldData() {
        log.debug("Cleaning old data with retention period: {} days", RETENTION_PERIOD.toDays());
        cleanOldData(RETENTION_PERIOD);
    }
    
    /**
     * Clear all historical data for an item
     */
    public void clearItemHistory(int itemId) {
        priceHistoryCache.remove(itemId);
        log.debug("Cleared historical data for item {}", itemId);
    }
    
    /**
     * Clear all historical data
     */
    public void clearAllHistory() {
        priceHistoryCache.clear();
        log.info("Cleared all historical data from cache");
    }
    
    /**
     * Get the number of stored price points for an item
     */
    public int getHistorySize(int itemId) {
        List<PricePoint> history = priceHistoryCache.get(itemId);
        return history != null ? history.size() : 0;
    }
    
    /**
     * Get total number of price points stored
     */
    public int getTotalHistorySize() {
        return priceHistoryCache.values().stream()
                .mapToInt(List::size)
                .sum();
    }
    
    /**
     * Get list of items with historical data
     */
    public Set<Integer> getTrackedItems() {
        return new HashSet<>(priceHistoryCache.keySet());
    }
}

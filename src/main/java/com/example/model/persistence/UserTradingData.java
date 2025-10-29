package com.example.model.persistence;

import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Root data model for user's trading data saved to JSON
 * This represents everything saved in ~/.runelite/ge-trading-assistant/{username}.json
 */
@Data
public class UserTradingData {
    
    // Metadata
    private String username;
    private Instant lastSaved;
    private String pluginVersion = "1.0.0";
    
    // Active trading state
    private List<FlipPositionData> activePositions = new ArrayList<>();
    private List<GEOfferData> trackedOffers = new ArrayList<>();
    private Map<String, Instant> offerPlacementTimes = new HashMap<>();
    
    // Transaction history
    private List<GETransactionRecord> transactionHistory = new ArrayList<>();
    
    // Completed flips history
    private List<CompletedFlipData> flipHistory = new ArrayList<>();
    
    // Watchlist
    private List<Integer> watchedItemIds = new ArrayList<>();
    
    // Performance statistics
    private PerformanceStats statistics = new PerformanceStats();
    
    /**
     * Performance statistics for the user
     */
    @Data
    public static class PerformanceStats {
        private int totalFlips = 0;
        private int successfulFlips = 0;
        private int failedFlips = 0;
        private long totalProfitGP = 0;
        private long totalLossGP = 0;
        private long netProfitGP = 0;
        private double winRate = 0.0;
        private long avgProfitPerFlip = 0;
        private long bestFlipProfit = 0;
        private long worstFlipLoss = 0;
        private Instant statsStartDate = Instant.now();
    }
}

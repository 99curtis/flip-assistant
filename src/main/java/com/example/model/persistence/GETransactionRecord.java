package com.example.model.persistence;

import com.example.model.enums.GEOfferType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Complete record of a GE transaction for persistence
 * Tracks all GE interactions including offers placed, modified, cancelled, and completed
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GETransactionRecord {
    private String transactionId; // Unique ID for this transaction
    private int itemId;
    private String itemName;
    private GEOfferType offerType; // BUY or SELL
    private int quantity;
    private long pricePerItem;
    private int slot; // GE slot number
    
    // Transaction lifecycle
    private Instant placedAt;
    private Instant completedAt;
    private Instant cancelledAt;
    private Instant modifiedAt;
    
    // Status tracking
    private String status; // PLACED, ACTIVE, PARTIAL, COMPLETED, CANCELLED
    private int quantityFilled;
    private long totalSpent; // For buys
    private long totalReceived; // For sells
    
    // Performance metrics
    private Long profitGP; // For sells (compared to buy price if tracked)
    private Double profitPercent;
    private Long holdDurationSeconds; // Time between buy and sell
    
    // Related transactions
    private String relatedBuyTransactionId; // Links sell to original buy
    
    // Context
    private String notes; // User notes or auto-generated context
    
    /**
     * Generate unique transaction ID
     */
    public static String generateTransactionId(int itemId, int slot, long timestamp) {
        return String.format("%d_%d_%d", itemId, slot, timestamp);
    }
}

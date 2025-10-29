package com.example.model.persistence;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

/**
 * Record of a completed flip for historical tracking
 */
@Data
@Builder
public class CompletedFlipData {
    private int itemId;
    private String itemName;
    private int quantity;
    private long buyPrice;
    private long sellPrice;
    private long profitGP;
    private double profitPercent;
    private Instant buyTime;
    private Instant sellTime;
    private long holdDurationSeconds;
    private boolean successful; // Profit > 0
    private String exitReason; // TAKE_PROFIT, STOP_LOSS, MANUAL, TIME_LIMIT, etc.
    private double confidenceScore; // If from trading signal
    private String entryCondition;
    
    // Link to transaction records
    private String buyTransactionId;
    private String sellTransactionId;
}

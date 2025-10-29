package com.example.model.persistence;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

/**
 * Serializable version of GEOffer for JSON persistence
 */
@Data
@Builder
public class GEOfferData {
    private int itemId;
    private String itemName;
    private String offerType; // BUY or SELL
    private int totalQuantity;
    private int quantityTraded;
    private long pricePerItem;
    private String state; // GrandExchangeOfferState as string
    private Instant placedAt;
    private long currentMarketPrice;
    private boolean needsAdjustment;
    private int slot; // GE slot number for tracking
}

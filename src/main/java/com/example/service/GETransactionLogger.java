package com.example.service;

import com.example.model.enums.GEOfferType;
import com.example.model.persistence.GETransactionRecord;
import com.example.model.persistence.UserTradingData;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;

/**
 * Logs all Grand Exchange interactions for comprehensive tracking
 * Records every offer placed, modified, cancelled, completed
 */
@Slf4j
@Singleton
public class GETransactionLogger {
    
    private final DataStorageService storageService;
    
    @Inject
    public GETransactionLogger(DataStorageService storageService) {
        this.storageService = storageService;
    }
    
    /**
     * Log when an offer is placed
     */
    public void logOfferPlaced(GrandExchangeOffer offer, int slot, String itemName) {
        try {
            UserTradingData data = storageService.getData();
            if (data == null) return;
            
            GEOfferType offerType = offer.getState() == GrandExchangeOfferState.BUYING 
                    ? GEOfferType.BUY 
                    : GEOfferType.SELL;
            
            String transactionId = GETransactionRecord.generateTransactionId(
                    offer.getItemId(), slot, System.currentTimeMillis());
            
            GETransactionRecord record = GETransactionRecord.builder()
                    .transactionId(transactionId)
                    .itemId(offer.getItemId())
                    .itemName(itemName)
                    .offerType(offerType)
                    .quantity(offer.getTotalQuantity())
                    .pricePerItem(offer.getPrice())
                    .slot(slot)
                    .placedAt(Instant.now())
                    .status("PLACED")
                    .quantityFilled(0)
                    .totalSpent(0)
                    .totalReceived(0)
                    .notes("Offer placed")
                    .build();
            
            data.getTransactionHistory().add(record);
            storageService.save();
            
            log.info("Logged offer placed: {} {} x {} at {}", 
                    offerType, offer.getTotalQuantity(), itemName, offer.getPrice());
            
        } catch (Exception e) {
            log.error("Failed to log offer placed", e);
        }
    }
    
    /**
     * Log when an offer is modified (price changed)
     */
    public void logOfferModified(int itemId, int slot, long oldPrice, long newPrice) {
        try {
            UserTradingData data = storageService.getData();
            if (data == null) return;
            
            // Find the most recent transaction for this item/slot
            GETransactionRecord record = findActiveTransaction(data, itemId, slot);
            if (record != null) {
                record.setModifiedAt(Instant.now());
                record.setPricePerItem(newPrice);
                record.setStatus("MODIFIED");
                record.setNotes(String.format("Price modified: %d → %d", oldPrice, newPrice));
                storageService.save();
                
                log.info("Logged offer modified: item {} slot {} price {} → {}", 
                        itemId, slot, oldPrice, newPrice);
            }
            
        } catch (Exception e) {
            log.error("Failed to log offer modified", e);
        }
    }
    
    /**
     * Log when an offer is partially filled
     */
    public void logOfferPartiallyFilled(GrandExchangeOffer offer, int slot) {
        try {
            UserTradingData data = storageService.getData();
            if (data == null) return;
            
            GETransactionRecord record = findActiveTransaction(data, offer.getItemId(), slot);
            if (record != null) {
                record.setStatus("PARTIAL");
                record.setQuantityFilled(offer.getQuantitySold());
                
                if (record.getOfferType() == GEOfferType.BUY) {
                    record.setTotalSpent(offer.getSpent());
                } else {
                    record.setTotalReceived(offer.getSpent()); // Spent = received for sells
                }
                
                record.setNotes(String.format("Partially filled: %d/%d", 
                        offer.getQuantitySold(), offer.getTotalQuantity()));
                storageService.save();
                
                log.debug("Logged partial fill: {} {}/{}", 
                        record.getItemName(), offer.getQuantitySold(), offer.getTotalQuantity());
            }
            
        } catch (Exception e) {
            log.error("Failed to log partial fill", e);
        }
    }
    
    /**
     * Log when an offer is completed
     */
    public String logOfferCompleted(GrandExchangeOffer offer, int slot) {
        try {
            UserTradingData data = storageService.getData();
            if (data == null) return null;
            
            GETransactionRecord record = findActiveTransaction(data, offer.getItemId(), slot);
            if (record != null) {
                record.setCompletedAt(Instant.now());
                record.setStatus("COMPLETED");
                record.setQuantityFilled(offer.getQuantitySold());
                
                if (record.getOfferType() == GEOfferType.BUY) {
                    record.setTotalSpent(offer.getSpent());
                } else {
                    record.setTotalReceived(offer.getSpent());
                    
                    // Try to calculate profit if we have a matching buy
                    calculateProfitForSell(data, record);
                }
                
                record.setNotes("Offer completed");
                storageService.save();
                
                log.info("Logged offer completed: {} {} x {} at {}", 
                        record.getOfferType(), offer.getQuantitySold(), 
                        record.getItemName(), offer.getPrice());
                
                return record.getTransactionId();
            }
            
        } catch (Exception e) {
            log.error("Failed to log offer completed", e);
        }
        
        return null;
    }
    
    /**
     * Log when an offer is cancelled
     */
    public void logOfferCancelled(int itemId, int slot, int quantityFilled, int quantityRemaining) {
        try {
            UserTradingData data = storageService.getData();
            if (data == null) return;
            
            GETransactionRecord record = findActiveTransaction(data, itemId, slot);
            if (record != null) {
                record.setCancelledAt(Instant.now());
                record.setStatus("CANCELLED");
                record.setQuantityFilled(quantityFilled);
                record.setNotes(String.format("Cancelled: %d filled, %d remaining", 
                        quantityFilled, quantityRemaining));
                storageService.save();
                
                log.info("Logged offer cancelled: {} filled={} remaining={}", 
                        record.getItemName(), quantityFilled, quantityRemaining);
            }
            
        } catch (Exception e) {
            log.error("Failed to log offer cancelled", e);
        }
    }
    
    /**
     * Find the most recent active transaction for an item/slot
     */
    private GETransactionRecord findActiveTransaction(UserTradingData data, int itemId, int slot) {
        // Search in reverse order (most recent first)
        for (int i = data.getTransactionHistory().size() - 1; i >= 0; i--) {
            GETransactionRecord record = data.getTransactionHistory().get(i);
            if (record.getItemId() == itemId && 
                record.getSlot() == slot && 
                record.getCompletedAt() == null && 
                record.getCancelledAt() == null) {
                return record;
            }
        }
        return null;
    }
    
    /**
     * Calculate profit for a sell transaction by finding matching buy
     */
    private void calculateProfitForSell(UserTradingData data, GETransactionRecord sellRecord) {
        // Find most recent completed buy for this item
        GETransactionRecord buyRecord = null;
        for (int i = data.getTransactionHistory().size() - 1; i >= 0; i--) {
            GETransactionRecord record = data.getTransactionHistory().get(i);
            if (record.getItemId() == sellRecord.getItemId() &&
                record.getOfferType() == GEOfferType.BUY &&
                record.getCompletedAt() != null &&
                record.getCompletedAt().isBefore(sellRecord.getCompletedAt())) {
                buyRecord = record;
                break;
            }
        }
        
        if (buyRecord != null) {
            long profitGP = sellRecord.getTotalReceived() - buyRecord.getTotalSpent();
            double profitPercent = (profitGP * 100.0) / buyRecord.getTotalSpent();
            
            long holdDuration = sellRecord.getCompletedAt().getEpochSecond() - 
                               buyRecord.getCompletedAt().getEpochSecond();
            
            sellRecord.setProfitGP(profitGP);
            sellRecord.setProfitPercent(profitPercent);
            sellRecord.setHoldDurationSeconds(holdDuration);
            sellRecord.setRelatedBuyTransactionId(buyRecord.getTransactionId());
            
            log.info("Calculated profit for flip: {} ({}) -> {} ({}), profit: {} gp ({}%), hold: {}s",
                    buyRecord.getPricePerItem(), buyRecord.getCompletedAt(),
                    sellRecord.getPricePerItem(), sellRecord.getCompletedAt(),
                    profitGP, String.format("%.2f", profitPercent), holdDuration);
        }
    }
    
    /**
     * Get transaction by ID
     */
    public GETransactionRecord getTransaction(String transactionId) {
        UserTradingData data = storageService.getData();
        if (data == null) return null;
        
        return data.getTransactionHistory().stream()
                .filter(t -> t.getTransactionId().equals(transactionId))
                .findFirst()
                .orElse(null);
    }
    
    /**
     * Get all transactions for an item
     */
    public java.util.List<GETransactionRecord> getTransactionsForItem(int itemId) {
        UserTradingData data = storageService.getData();
        if (data == null) return java.util.Collections.emptyList();
        
        return data.getTransactionHistory().stream()
                .filter(t -> t.getItemId() == itemId)
                .collect(java.util.stream.Collectors.toList());
    }
}

package com.example.service;

import com.example.GETradingAssistantConfig;
import com.example.model.GEOffer;
import com.example.model.ItemMarketData;
import com.example.model.enums.GEOfferType;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.client.game.ItemManager;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service to track active Grand Exchange offers
 * Monitors offer progress and suggests price adjustments for quick flips
 */
@Slf4j
@Singleton
public class GEOfferTrackingService {
    
    private final Client client;
    private final ItemManager itemManager;
    private final GEPriceService priceService;
    private final GETradingAssistantConfig config;
    
    // Track when offers were placed
    private final Map<String, Instant> offerPlacementTimes = new ConcurrentHashMap<>();
    
    // Cache of active offer item IDs (thread-safe)
    private final java.util.Set<Integer> activeOfferItemIds = ConcurrentHashMap.newKeySet();
    
    // Cache of active offers (thread-safe, updated on client thread)
    private final List<GEOffer> cachedOffers = new java.util.concurrent.CopyOnWriteArrayList<>();
    
    // Configuration for quick flips
    private static final double PRICE_ADJUSTMENT_THRESHOLD = 0.02; // 2% difference triggers adjustment
    
    @Inject
    public GEOfferTrackingService(Client client, ItemManager itemManager, 
                                  GEPriceService priceService,
                                  GETradingAssistantConfig config) {
        this.client = client;
        this.itemManager = itemManager;
        this.priceService = priceService;
        this.config = config;
    }
    
    /**
     * Get all current active GE offers
     * MUST be called from client thread (uses ItemManager)
     */
    public List<GEOffer> getCurrentOffers() {
        List<GEOffer> offers = new ArrayList<>();
        
        if (client.getGameState() != net.runelite.api.GameState.LOGGED_IN) {
            return offers;
        }
        
        // Clear and rebuild the cache
        activeOfferItemIds.clear();
        cachedOffers.clear();
        
        // Get GE offers from client (slots 0-7)
        for (int slot = 0; slot < 8; slot++) {
            GrandExchangeOffer offer = client.getGrandExchangeOffers()[slot];
            
            if (offer == null || offer.getState() == GrandExchangeOfferState.EMPTY) {
                continue;
            }
            
            // Only track active offers
            if (offer.getState() != GrandExchangeOfferState.BUYING && 
                offer.getState() != GrandExchangeOfferState.SELLING) {
                continue;
            }
            
            // Add to cache
            activeOfferItemIds.add(offer.getItemId());
            
            GEOffer geOffer = createGEOffer(offer, slot);
            if (geOffer != null) {
                offers.add(geOffer);
                cachedOffers.add(geOffer);
            }
        }
        
        return offers;
    }
    
    /**
     * Get cached active offers (thread-safe, does not require client thread)
     * Returns the last cached snapshot of offers
     */
    public List<GEOffer> getCachedOffers() {
        return new ArrayList<>(cachedOffers);
    }
    
    /**
     * Get cached set of active offer item IDs (thread-safe)
     * This can be called from any thread without causing client thread assertions
     */
    public java.util.Set<Integer> getActiveOfferItemIds() {
        return new java.util.HashSet<>(activeOfferItemIds);
    }
    
    /**
     * Create GEOffer from GrandExchangeOffer
     */
    private GEOffer createGEOffer(GrandExchangeOffer offer, int slot) {
        try {
            int itemId = offer.getItemId();
            String itemName = getItemName(itemId);
            
            // Determine offer type
            GEOfferType offerType = offer.getState() == GrandExchangeOfferState.BUYING 
                    ? GEOfferType.BUY 
                    : GEOfferType.SELL;
            
            // Get placement time (or estimate it)
            String offerKey = generateOfferKey(itemId, slot);
            Instant placedAt = offerPlacementTimes.computeIfAbsent(offerKey, k -> Instant.now());
            
            // Get current market price
            long currentMarketPrice = getCurrentMarketPrice(itemId, offerType);
            
            // Build offer
            GEOffer geOffer = GEOffer.builder()
                    .itemId(itemId)
                    .itemName(itemName)
                    .offerType(offerType)
                    .totalQuantity(offer.getTotalQuantity())
                    .quantityTraded(offer.getQuantitySold())
                    .pricePerItem(offer.getPrice())
                    .state(offer.getState())
                    .placedAt(placedAt)
                    .currentMarketPrice(currentMarketPrice)
                    .needsAdjustment(false)
                    .build();
            
            // Check if adjustment needed
            evaluateAdjustmentNeeded(geOffer);
            
            return geOffer;
            
        } catch (Exception e) {
            log.error("Error creating GEOffer", e);
            return null;
        }
    }
    
    /**
     * Evaluate if offer needs price adjustment
     */
    private void evaluateAdjustmentNeeded(GEOffer offer) {
        // Use config setting for stale threshold
        int staleThreshold = config.quickFlipStaleMinutes();
        
        // If offer has been active for a while with no/little progress
        boolean isStale = offer.isStale(staleThreshold);
        boolean lowProgress = offer.getProgressPercent() < 25.0;
        
        if (isStale && lowProgress) {
            offer.setNeedsAdjustment(true);
            log.debug("Offer needs adjustment: {} - stale for {} minutes, {}% progress",
                    offer.getItemName(), offer.getMinutesSincePlaced(), 
                    String.format("%.1f", offer.getProgressPercent()));
            return;
        }
        
        // Check if price is off from market
        if (offer.getCurrentMarketPrice() > 0) {
            double priceDiff;
            
            if (offer.getOfferType() == GEOfferType.BUY) {
                // Buy offer: check if we're offering too low
                priceDiff = (offer.getCurrentMarketPrice() - offer.getPricePerItem()) / 
                           (double) offer.getCurrentMarketPrice();
            } else {
                // Sell offer: check if we're asking too high
                priceDiff = (offer.getPricePerItem() - offer.getCurrentMarketPrice()) / 
                           (double) offer.getCurrentMarketPrice();
            }
            
            if (Math.abs(priceDiff) > PRICE_ADJUSTMENT_THRESHOLD) {
                offer.setNeedsAdjustment(true);
                log.debug("Offer needs adjustment: {} - price {} vs market {}, diff: {}%",
                        offer.getItemName(), offer.getPricePerItem(), 
                        offer.getCurrentMarketPrice(), String.format("%.1f", priceDiff * 100));
            }
        }
    }
    
    /**
     * Get current market price for comparison
     */
    private long getCurrentMarketPrice(int itemId, GEOfferType offerType) {
        try {
            ItemMarketData marketData = priceService.fetchItemPrice(itemId);
            if (marketData != null) {
                return offerType == GEOfferType.BUY 
                        ? marketData.getLastBuyPrice() 
                        : marketData.getLastSellPrice();
            }
        } catch (Exception e) {
            log.debug("Could not fetch market price for item {}", itemId);
        }
        return 0;
    }
    
    /**
     * Get suggested adjusted price
     */
    public long getSuggestedAdjustedPrice(GEOffer offer) {
        if (offer.getCurrentMarketPrice() == 0) {
            // If no market data, suggest small increment/decrement
            if (offer.getOfferType() == GEOfferType.BUY) {
                return offer.getPricePerItem() + Math.max(1, offer.getPricePerItem() / 100); // +1%
            } else {
                return offer.getPricePerItem() - Math.max(1, offer.getPricePerItem() / 100); // -1%
            }
        }
        
        // Use market price as base
        if (offer.getOfferType() == GEOfferType.BUY) {
            // For buy: offer slightly above current buy price
            return (long) (offer.getCurrentMarketPrice() * 1.01);
        } else {
            // For sell: offer slightly below current sell price
            return (long) (offer.getCurrentMarketPrice() * 0.99);
        }
    }
    
    /**
     * Mark offer as adjusted (reset timer)
     */
    public void markOfferAdjusted(int itemId, int slot) {
        String offerKey = generateOfferKey(itemId, slot);
        offerPlacementTimes.put(offerKey, Instant.now());
        log.info("Offer adjusted: item {}, slot {}", itemId, slot);
    }
    
    /**
     * Clear offer from tracking
     */
    public void clearOffer(int itemId, int slot) {
        String offerKey = generateOfferKey(itemId, slot);
        offerPlacementTimes.remove(offerKey);
    }
    
    /**
     * Clear all tracked offers
     */
    public void clearAllOffers() {
        offerPlacementTimes.clear();
    }
    
    /**
     * Get item name
     */
    private String getItemName(int itemId) {
        if (itemManager != null) {
            String name = itemManager.getItemComposition(itemId).getName();
            if (name != null && !name.isEmpty()) {
                return name;
            }
        }
        return "Item " + itemId;
    }
    
    /**
     * Generate unique key for offer tracking
     */
    private String generateOfferKey(int itemId, int slot) {
        return itemId + "_" + slot;
    }
}

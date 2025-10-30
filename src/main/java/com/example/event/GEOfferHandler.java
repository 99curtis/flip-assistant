package com.example.event;

import com.example.model.FlipPosition;
import com.example.model.ItemMarketData;
import com.example.model.PositionEvent;
import com.example.model.enums.PositionHealth;
import com.example.model.enums.PositionStatus;
import com.example.service.GEOfferTrackingService;
import com.example.service.GEPriceService;
import com.example.service.GETransactionLogger;
import com.example.service.PositionManagerService;
import com.example.ui.GETradingPanel;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.util.ArrayList;

/**
 * Handles Grand Exchange offer events to track position lifecycle
 */
@Slf4j
@Singleton
public class GEOfferHandler {
    
    private final PositionManagerService positionManagerService;
    private final ItemManager itemManager;
    private final GEOfferTrackingService offerTrackingService;
    private final GETradingPanel panel;
    private final GETransactionLogger transactionLogger;
    private final GEPriceService gePriceService;
    
    @Inject
    public GEOfferHandler(PositionManagerService positionManagerService, 
                         ItemManager itemManager,
                         GEOfferTrackingService offerTrackingService,
                         GETradingPanel panel,
                         GETransactionLogger transactionLogger,
                         GEPriceService gePriceService) {
        this.positionManagerService = positionManagerService;
        this.itemManager = itemManager;
        this.offerTrackingService = offerTrackingService;
        this.panel = panel;
        this.transactionLogger = transactionLogger;
        this.gePriceService = gePriceService;
    }
    
    /**
     * Handle GE offer changes
     */
    @Subscribe
    public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged event) {
        GrandExchangeOffer offer = event.getOffer();
        
        if (offer == null) {
            return;
        }
        
        // Update the offer tracking cache whenever offers change
        // This ensures the active offer item IDs cache stays up to date
        try {
            offerTrackingService.getCurrentOffers();
        } catch (Exception e) {
            log.debug("Error updating offer tracking cache: {}", e.getMessage());
        }
        
        int itemId = offer.getItemId();
        GrandExchangeOfferState state = offer.getState();
        boolean isBuyOffer = (offer.getQuantitySold() > 0 && offer.getSpent() > 0);
        
        log.debug("Processing GE offer for item {}: state={}, isBuyOffer={}", 
                itemId, state, isBuyOffer);
        
        // Log offer placement
        if (state == GrandExchangeOfferState.BUYING || state == GrandExchangeOfferState.SELLING) {
            String itemName = getItemName(itemId);
            transactionLogger.logOfferPlaced(offer, event.getSlot(), itemName);
            
            // Log partial fills
            if (offer.getQuantitySold() > 0 && offer.getQuantitySold() < offer.getTotalQuantity()) {
                transactionLogger.logOfferPartiallyFilled(offer, event.getSlot());
            }
        }
        
        // Check if this is a buy offer that just completed
        if (isBuyOffer && state == GrandExchangeOfferState.BOUGHT) {
            transactionLogger.logOfferCompleted(offer, event.getSlot());
            handleBuyOfferCompleted(offer);
            // Clear from offer tracking since it's complete
            offerTrackingService.clearOffer(itemId, event.getSlot());
        }
        
        // Check if this is a sell offer that just completed
        if (!isBuyOffer && state == GrandExchangeOfferState.SOLD) {
            transactionLogger.logOfferCompleted(offer, event.getSlot());
            handleSellOfferCompleted(offer);
            // Clear from offer tracking since it's complete
            offerTrackingService.clearOffer(itemId, event.getSlot());
        }
        
        // Log cancelled offers
        if (state == GrandExchangeOfferState.CANCELLED_BUY || state == GrandExchangeOfferState.CANCELLED_SELL) {
            int quantityFilled = offer.getQuantitySold();
            int quantityRemaining = offer.getTotalQuantity() - quantityFilled;
            transactionLogger.logOfferCancelled(itemId, event.getSlot(), quantityFilled, quantityRemaining);
            offerTrackingService.clearOffer(itemId, event.getSlot());
        }
        
        // Update active positions with current prices
        if (state == GrandExchangeOfferState.BUYING || state == GrandExchangeOfferState.SELLING) {
            updateActivePosition(offer);
        }
        
        // Refresh the GE offers section in the panel
        panel.refresh();
    }
    
    /**
     * Handle completed buy offer - create new position
     */
    private void handleBuyOfferCompleted(GrandExchangeOffer offer) {
        int itemId = offer.getItemId();
        int quantity = offer.getQuantitySold();
        int price = offer.getPrice();
        
        log.info("Buy offer completed: {} x item {} at {} gp", quantity, itemId, price);
        
        // Fetch current market data to get real sell price
        ItemMarketData marketData = gePriceService.fetchItemPrice(itemId);
        long targetSellPrice = marketData != null ? 
                marketData.getLastSellPrice() : 
                calculateTargetSellPrice(price);
        
        // Create new position
        FlipPosition position = FlipPosition.builder()
                .itemId(itemId)
                .itemName(getItemName(itemId))
                .quantity(quantity)
                .buyPrice(price)
                .targetSellPrice(targetSellPrice)
                .currentMarketPrice(price)
                .buyStatus(PositionStatus.CLOSED) // Buy is complete
                .sellStatus(PositionStatus.ACTIVE) // Sell is pending
                .positionOpenedAt(Instant.now())
                .estimatedExitTime(Instant.now().plusSeconds(3600 * 24)) // 24 hours
                .currentProfitGP(0.0)
                .currentProfitPercent(0.0)
                .stopLossPrice(0) // Will be calculated
                .takeProfitPrice(0) // Will be calculated
                .stopLossTriggered(false)
                .takeProfitTriggered(false)
                .exitStrategy(null)
                .entryCondition("Manual buy via GE")
                .currentCondition("Position opened")
                .events(new ArrayList<>())
                .health(PositionHealth.HEALTHY)
                .build();
        
        // Track the position
        positionManagerService.trackPosition(position);
    }
    
    /**
     * Handle completed sell offer - close position
     */
    private void handleSellOfferCompleted(GrandExchangeOffer offer) {
        int itemId = offer.getItemId();
        int quantity = offer.getQuantitySold();
        int sellPrice = offer.getPrice();
        
        log.info("Sell offer completed: {} x item {} at {} gp", quantity, itemId, sellPrice);
        
        // Get the position
        FlipPosition position = positionManagerService.getPosition(itemId);
        
        if (position != null) {
            // Update position
            position.setSellStatus(PositionStatus.CLOSED);
            position.setCurrentMarketPrice(sellPrice);
            
            // Calculate final profit
            long invested = position.getBuyPrice() * position.getQuantity();
            long revenue = sellPrice * position.getQuantity();
            double profitGP = revenue - invested;
            double profitPercent = (profitGP / invested) * 100.0;
            
            position.setCurrentProfitGP(profitGP);
            position.setCurrentProfitPercent(profitPercent);
            
            // Create closed event
            PositionEvent closedEvent = PositionEvent.builder()
                    .eventType("CLOSED")
                    .eventTime(Instant.now())
                    .price(sellPrice)
                    .profitGP(profitGP)
                    .profitPercent(profitPercent)
                    .message(String.format("Position closed: %s %.1f%% (%,d gp)",
                            profitGP > 0 ? "PROFIT" : "LOSS",
                            Math.abs(profitPercent),
                            (long)Math.abs(profitGP)))
                    .build();
            
            position.getEvents().add(closedEvent);
            
            // Calculate hold duration
            long holdDuration = Instant.now().getEpochSecond() - 
                                position.getPositionOpenedAt().getEpochSecond();
            
            log.info("Position closed for {}: {}% profit ({} gp) in {}s",
                    position.getItemName(),
                    String.format("%.1f", profitPercent),
                    (long)profitGP,
                    holdDuration);
            
            // Remove from active tracking (should be saved to history first)
            positionManagerService.removePosition(itemId);
        }
    }
    
    /**
     * Update active position with current offer data
     */
    private void updateActivePosition(GrandExchangeOffer offer) {
        int itemId = offer.getItemId();
        FlipPosition position = positionManagerService.getPosition(itemId);
        
        if (position != null) {
            // Update current market price based on offer
            long currentPrice = offer.getPrice();
            positionManagerService.updatePositionStatus(position, currentPrice);
        }
    }
    
    /**
     * Calculate target sell price (20% profit target)
     */
    private long calculateTargetSellPrice(int buyPrice) {
        // Use the instant sell price from current market data instead of fixed 20% markup
        // Note: This method is called when we only have item price from a completed buy offer
        // We should ideally fetch current market data, but as a fallback, use a small margin
        // since instant flips typically have 1-5% margins, not 20%
        return (long)(buyPrice * 1.02); // 2% margin as realistic instant flip target
    }
    
    /**
     * Get item name from ID
     */
    private String getItemName(int itemId) {
        // Use RuneLite's ItemManager to get actual item names
        if (itemManager != null) {
            String name = itemManager.getItemComposition(itemId).getName();
            if (name != null && !name.isEmpty()) {
                return name;
            }
        }
        // Fallback if ItemManager unavailable
        return "Item " + itemId;
    }
}

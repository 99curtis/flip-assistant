package com.example.service;

import com.example.GETradingAssistantConfig;
import com.example.model.ItemMarketData;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.*;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.KeyManager;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.awt.event.KeyEvent;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Clipboard;

/**
 * Service that handles keybinds for auto-filling GE offer prices
 * Uses clipboard to copy prices for pasting into GE interface
 */
@Slf4j
@Singleton
public class GEKeybindService implements KeyListener {
    
    private final Client client;
    private final GETradingAssistantConfig config;
    private final GEPriceService gePriceService;
    private final ClientThread clientThread;
    private final KeyManager keyManager;
    
    private int lastGEItemId = -1;
    private boolean isBuyOffer = false;
    
    @Inject
    public GEKeybindService(
            Client client,
            GETradingAssistantConfig config,
            GEPriceService gePriceService,
            ClientThread clientThread,
            KeyManager keyManager) {
        this.client = client;
        this.config = config;
        this.gePriceService = gePriceService;
        this.clientThread = clientThread;
        this.keyManager = keyManager;
    }
    
    /**
     * Get the last GE item ID that was detected
     */
    public int getLastGEItemId() {
        return lastGEItemId;
    }
    
    /**
     * Start listening for keybinds
     */
    public void startUp() {
        keyManager.registerKeyListener(this);
        log.info("GE Keybind Service started");
    }
    
    /**
     * Stop listening for keybinds
     */
    public void shutDown() {
        keyManager.unregisterKeyListener(this);
        log.info("GE Keybind Service stopped");
    }
    
    /**
     * Track GE offer setups by monitoring menu options
     */
    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked event) {
        // Detect when player clicks on an item in GE to set up offer
        String menuOption = event.getMenuOption();
        
        if (menuOption == null) {
            return;
        }
        
        // Track buy/sell clicks
        if (menuOption.contains("Buy") || menuOption.contains("Sell")) {
            isBuyOffer = menuOption.contains("Buy");
            
            // Try to get item ID from the widget
            Widget widget = event.getWidget();
            if (widget != null) {
                lastGEItemId = widget.getItemId();
                log.debug("GE offer detected - Item: {}, Type: {}", lastGEItemId, isBuyOffer ? "BUY" : "SELL");
            }
        }
    }
    
    /**
     * Check for active GE price input screen
     * This runs frequently to detect when the GE price interface is open
     */
    @Subscribe
    public void onScriptPostFired(ScriptPostFired event) {
        // Update the GE item tracking by checking the GE widgets
        updateGEItemTracking();
    }
    
    /**
     * Update tracking of current GE item by checking widgets and active offers
     * This allows the overlay to show even when manually changing prices
     */
    private void updateGEItemTracking() {
        try {
            // Check all GE offer slots for active offers being set up
            GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
            if (offers == null) {
                return;
            }
            
            // Look for the most recently interacted with offer
            // Check if the GE interface is open (widget group 465 is GE offer setup)
            Widget geRootWidget = client.getWidget(465, 2);
            
            if (geRootWidget != null && !geRootWidget.isHidden()) {
                // GE offer window is open, try to find which item
                for (int slot = 0; slot < offers.length; slot++) {
                    GrandExchangeOffer offer = offers[slot];
                    if (offer != null && offer.getItemId() > 0) {
                        // Check if this offer is being actively configured
                        GrandExchangeOfferState state = offer.getState();
                        if (state == GrandExchangeOfferState.BUYING || 
                            state == GrandExchangeOfferState.SELLING) {
                            int itemId = offer.getItemId();
                            if (itemId != lastGEItemId && itemId > 0) {
                                lastGEItemId = itemId;
                                isBuyOffer = (state == GrandExchangeOfferState.BUYING);
                                log.debug("Updated GE item tracking from active offer: {} ({})", 
                                        itemId, isBuyOffer ? "BUY" : "SELL");
                            }
                            break; // Found an active offer
                        }
                    }
                }
            } else {
                // GE window might be closed, but don't clear immediately
                // to allow overlay to stay visible briefly
            }
        } catch (Exception e) {
            log.debug("Error updating GE item tracking: {}", e.getMessage());
        }
    }
    
    @Override
    public void keyTyped(KeyEvent e) {
        // Not used
    }
    
    @Override
    public void keyPressed(KeyEvent e) {
        if (!config.enableKeybinds()) {
            return;
        }
        
        // Check if either keybind is pressed
        if (config.fillBuyPriceKeybind().matches(e)) {
            e.consume(); // Prevent the key from being typed
            fillBuyPrice();
        } else if (config.fillSellPriceKeybind().matches(e)) {
            e.consume(); // Prevent the key from being typed
            fillSellPrice();
        }
    }
    
    @Override
    public void keyReleased(KeyEvent e) {
        // Not used
    }
    
    /**
     * Fill the buy price based on instant sell + offset
     * Copies price to clipboard for easy pasting
     */
    private void fillBuyPrice() {
        clientThread.invoke(() -> {
            try {
                if (lastGEItemId == -1) {
                    showMessage("No item selected. Click an item in the GE first.");
                    return;
                }
                
                ItemMarketData marketData = gePriceService.getLatestPrice(lastGEItemId);
                if (marketData == null) {
                    showMessage("No price data available for this item.");
                    return;
                }
                
                // Buy price = instant sell price + offset
                long instantSellPrice = marketData.getLastSellPrice();
                int offset = config.buyPriceOffset();
                long buyPrice = instantSellPrice + offset;
                
                // Ensure price is positive
                if (buyPrice <= 0) {
                    buyPrice = 1;
                }
                
                log.info("Buy price for item {}: {} (instant sell {} + {})",
                        lastGEItemId, buyPrice, instantSellPrice, offset);
                
                // Copy price to clipboard
                copyToClipboard(String.valueOf(buyPrice));
                
                // Show message to user
                showMessage(String.format("Buy: %,d gp (copied to clipboard) | Inst sell: %,d +%d", 
                        buyPrice, instantSellPrice, offset));
                
            } catch (Exception e) {
                log.error("Error filling buy price", e);
                showMessage("Error: " + e.getMessage());
            }
        });
    }
    
    /**
     * Fill the sell price based on instant buy - offset
     * Copies price to clipboard for easy pasting
     */
    private void fillSellPrice() {
        clientThread.invoke(() -> {
            try {
                if (lastGEItemId == -1) {
                    showMessage("No item selected. Click an item in the GE first.");
                    return;
                }
                
                ItemMarketData marketData = gePriceService.getLatestPrice(lastGEItemId);
                if (marketData == null) {
                    showMessage("No price data available for this item.");
                    return;
                }
                
                // Sell price = instant buy price - offset
                long instantBuyPrice = marketData.getLastBuyPrice();
                int offset = config.sellPriceOffset();
                long sellPrice = instantBuyPrice - offset;
                
                // Ensure price is positive
                if (sellPrice <= 0) {
                    sellPrice = 1;
                }
                
                log.info("Sell price for item {}: {} (instant buy {} - {})",
                        lastGEItemId, sellPrice, instantBuyPrice, offset);
                
                // Copy price to clipboard
                copyToClipboard(String.valueOf(sellPrice));
                
                // Show message to user
                showMessage(String.format("Sell: %,d gp (copied to clipboard) | Inst buy: %,d -%d", 
                        sellPrice, instantBuyPrice, offset));
                
            } catch (Exception e) {
                log.error("Error filling sell price", e);
                showMessage("Error: " + e.getMessage());
            }
        });
    }
    
    /**
     * Copy text to system clipboard
     */
    private void copyToClipboard(String text) {
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            StringSelection selection = new StringSelection(text);
            clipboard.setContents(selection, null);
            log.debug("Copied to clipboard: {}", text);
        } catch (Exception e) {
            log.error("Failed to copy to clipboard", e);
        }
    }
    
    /**
     * Show a game message to the user
     */
    private void showMessage(String message) {
        try {
            client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", message, null);
        } catch (Exception e) {
            log.error("Failed to show message", e);
        }
    }
}

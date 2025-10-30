package com.example.ui.overlay;

import com.example.GETradingAssistantConfig;
import com.example.model.ItemMarketData;
import com.example.service.GEKeybindService;
import com.example.service.GEPriceService;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.awt.*;

/**
 * Overlay that displays buy/sell price hints when setting up GE offers
 * Shows in the corner near the chatbox
 */
@Slf4j
@Singleton
public class GEPriceHintOverlay extends Overlay {
    
    private final GETradingAssistantConfig config;
    private final GEPriceService gePriceService;
    private final GEKeybindService keybindService;
    
    private static final Color BACKGROUND_COLOR = new Color(0, 0, 0, 180);
    private static final Color BORDER_COLOR = new Color(70, 70, 70);
    private static final Color BUY_COLOR = new Color(76, 175, 80);  // Green
    private static final Color SELL_COLOR = new Color(244, 67, 54); // Red
    private static final Color TEXT_COLOR = new Color(255, 255, 255);
    private static final Color SUBTITLE_COLOR = new Color(180, 180, 180);
    
    private static final Font TITLE_FONT = new Font("Arial", Font.BOLD, 12);
    private static final Font PRICE_FONT = new Font("Arial", Font.BOLD, 14);
    private static final Font SUBTITLE_FONT = new Font("Arial", Font.PLAIN, 10);
    
    @Inject
    public GEPriceHintOverlay(
            GETradingAssistantConfig config,
            GEPriceService gePriceService,
            GEKeybindService keybindService) {
        this.config = config;
        this.gePriceService = gePriceService;
        this.keybindService = keybindService;
        
        setPosition(OverlayPosition.BOTTOM_RIGHT);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }
    
    @Override
    public Dimension render(Graphics2D graphics) {
        // Only show if keybinds are enabled
        if (!config.enableKeybinds()) {
            return null;
        }
        
        // Check if any GE widget is visible (simplified check)
        // Instead of checking specific deprecated widgets, check if we have an item ID
        int itemId = keybindService.getLastGEItemId();
        if (itemId == -1) {
            return null;
        }
        
        // Get market data
        ItemMarketData marketData = gePriceService.getLatestPrice(itemId);
        if (marketData == null) {
            return null;
        }
        
        // Calculate prices
        long instantBuyPrice = marketData.getLastBuyPrice();
        long instantSellPrice = marketData.getLastSellPrice();
        int buyOffset = config.buyPriceOffset();
        int sellOffset = config.sellPriceOffset();
        long suggestedBuyPrice = instantSellPrice + buyOffset;
        long suggestedSellPrice = instantBuyPrice - sellOffset;
        
        // Ensure positive prices
        if (suggestedBuyPrice <= 0) suggestedBuyPrice = 1;
        if (suggestedSellPrice <= 0) suggestedSellPrice = 1;
        
        // Draw the overlay
        return drawPriceHint(graphics, marketData.getItemName(), 
                instantBuyPrice, instantSellPrice,
                suggestedBuyPrice, suggestedSellPrice,
                buyOffset, sellOffset);
    }
    
    /**
     * Draw the price hint panel
     */
    private Dimension drawPriceHint(Graphics2D graphics, String itemName,
                                    long instantBuy, long instantSell,
                                    long suggestedBuy, long suggestedSell,
                                    int buyOffset, int sellOffset) {
        
        int width = 250;
        int height = 140;
        int padding = 8;
        int x = 10;
        int y = 10;
        
        // Draw background
        graphics.setColor(BACKGROUND_COLOR);
        graphics.fillRoundRect(x, y, width, height, 5, 5);
        
        // Draw border
        graphics.setColor(BORDER_COLOR);
        graphics.setStroke(new BasicStroke(1));
        graphics.drawRoundRect(x, y, width, height, 5, 5);
        
        int currentY = y + padding + 12;
        
        // Draw item name
        graphics.setFont(TITLE_FONT);
        graphics.setColor(TEXT_COLOR);
        String truncatedName = truncateString(graphics, itemName, width - padding * 2);
        graphics.drawString(truncatedName, x + padding, currentY);
        currentY += 18;
        
        // Draw separator line
        graphics.setColor(BORDER_COLOR);
        graphics.drawLine(x + padding, currentY, x + width - padding, currentY);
        currentY += 12;
        
        // Draw buy price info
        graphics.setFont(SUBTITLE_FONT);
        graphics.setColor(BUY_COLOR);
        graphics.drawString("BUY", x + padding, currentY);
        
        graphics.setFont(PRICE_FONT);
        graphics.setColor(TEXT_COLOR);
        String buyPriceStr = formatPrice(suggestedBuy);
        graphics.drawString(buyPriceStr, x + padding + 35, currentY);
        currentY += 14;
        
        // Draw buy formula
        graphics.setFont(SUBTITLE_FONT);
        graphics.setColor(SUBTITLE_COLOR);
        String buyFormula = String.format("(Inst sell: %s %s%d)", 
                formatPrice(instantSell), buyOffset >= 0 ? "+" : "", buyOffset);
        graphics.drawString(buyFormula, x + padding + 35, currentY);
        currentY += 18;
        
        // Draw sell price info
        graphics.setFont(SUBTITLE_FONT);
        graphics.setColor(SELL_COLOR);
        graphics.drawString("SELL", x + padding, currentY);
        
        graphics.setFont(PRICE_FONT);
        graphics.setColor(TEXT_COLOR);
        String sellPriceStr = formatPrice(suggestedSell);
        graphics.drawString(sellPriceStr, x + padding + 35, currentY);
        currentY += 14;
        
        // Draw sell formula
        graphics.setFont(SUBTITLE_FONT);
        graphics.setColor(SUBTITLE_COLOR);
        String sellFormula = String.format("(Inst buy: %s -%d)", 
                formatPrice(instantBuy), sellOffset);
        graphics.drawString(sellFormula, x + padding + 35, currentY);
        
        return new Dimension(width, height);
    }
    
    /**
     * Format price with K/M suffixes
     */
    private String formatPrice(long price) {
        if (price >= 1_000_000) {
            return String.format("%.1fM", price / 1_000_000.0);
        } else if (price >= 1_000) {
            return String.format("%.1fK", price / 1_000.0);
        } else {
            return String.valueOf(price);
        }
    }
    
    /**
     * Truncate string to fit within width
     */
    private String truncateString(Graphics2D graphics, String text, int maxWidth) {
        FontMetrics metrics = graphics.getFontMetrics();
        if (metrics.stringWidth(text) <= maxWidth) {
            return text;
        }
        
        String suffix = "...";
        int suffixWidth = metrics.stringWidth(suffix);
        int availableWidth = maxWidth - suffixWidth;
        
        for (int i = text.length() - 1; i > 0; i--) {
            String truncated = text.substring(0, i);
            if (metrics.stringWidth(truncated) <= availableWidth) {
                return truncated + suffix;
            }
        }
        
        return suffix;
    }
}

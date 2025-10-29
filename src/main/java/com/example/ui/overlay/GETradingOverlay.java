package com.example.ui.overlay;

import com.example.model.FlipPosition;
import com.example.model.TradingRecommendation;
import com.example.model.enums.PositionHealth;
import com.example.service.PositionManagerService;
import com.example.service.RecommendationEngine;
import com.example.util.ColorScheme;
import com.example.util.PriceFormatter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.PanelComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.*;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Overlay displayed at Grand Exchange showing active positions and top recommendations
 */
@Slf4j
public class GETradingOverlay extends Overlay {
    
    private final Client client;
    private final PositionManagerService positionManager;
    private final RecommendationEngine recommendationEngine;
    private final PanelComponent panelComponent = new PanelComponent();
    
    private static final int MAX_RECOMMENDATIONS = 3;
    private static final int MAX_POSITIONS = 5;
    
    // Cache to prevent excessive calls
    private List<TradingRecommendation> cachedRecommendations = new ArrayList<>();
    private Instant lastRecommendationFetch = Instant.EPOCH;
    private static final Duration RECOMMENDATION_CACHE_DURATION = Duration.ofSeconds(30);
    
    @Inject
    public GETradingOverlay(Client client, 
                            PositionManagerService positionManager,
                            RecommendationEngine recommendationEngine) {
        this.client = client;
        this.positionManager = positionManager;
        this.recommendationEngine = recommendationEngine;
        
        setPosition(OverlayPosition.TOP_LEFT);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }
    
    @Override
    public Dimension render(Graphics2D graphics) {
        // Only show at Grand Exchange
        if (!isAtGrandExchange()) {
            return null;
        }
        
        panelComponent.getChildren().clear();
        
        // Title
        panelComponent.getChildren().add(TitleComponent.builder()
                .text("GE Trading Assistant")
                .color(ColorScheme.ACCENT)
                .build());
        
        // Active positions section
        renderActivePositions();
        
        // Separator
        panelComponent.getChildren().add(LineComponent.builder()
                .left("━━━━━━━━━━━━━━━━━━")
                .build());
        
        // Top recommendations section
        renderTopRecommendations();
        
        // GE slots info
        renderSlotsInfo();
        
        return panelComponent.render(graphics);
    }
    
    private void renderActivePositions() {
        List<FlipPosition> positions = positionManager.getActivePositions();
        
        if (positions.isEmpty()) {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Active Positions")
                    .leftColor(ColorScheme.TEXT_SECONDARY)
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("  No active positions")
                    .leftColor(ColorScheme.TEXT_MUTED)
                    .build());
            return;
        }
        
        // Section header
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Active Positions")
                .right(String.valueOf(positions.size()))
                .leftColor(ColorScheme.TEXT_PRIMARY)
                .rightColor(ColorScheme.TEXT_SECONDARY)
                .build());
        
        // Show up to MAX_POSITIONS
        int count = 0;
        long totalPL = 0;
        
        for (FlipPosition position : positions) {
            if (count < MAX_POSITIONS) {
                renderPositionLine(position);
            }
            totalPL += position.getCurrentProfitGP();
            count++;
        }
        
        // Total P/L
        if (count > 0) {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("  Total P/L:")
                    .right(PriceFormatter.formatGP(totalPL))
                    .leftColor(ColorScheme.TEXT_SECONDARY)
                    .rightColor(totalPL >= 0 ? ColorScheme.PROFIT : ColorScheme.LOSS)
                    .build());
        }
        
        // Show if more positions exist
        if (count > MAX_POSITIONS) {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left(String.format("  +%d more...", count - MAX_POSITIONS))
                    .leftColor(ColorScheme.TEXT_MUTED)
                    .build());
        }
    }
    
    private void renderPositionLine(FlipPosition position) {
        // Health indicator
        String healthDot = getHealthDot(position.getHealth());
        
        // Position summary
        String positionText = String.format("%s %s x%d",
                healthDot,
                position.getItemName(),
                position.getQuantity());
        
        String plText = PriceFormatter.formatGP((long) position.getCurrentProfitGP());
        Color plColor = position.getCurrentProfitGP() >= 0 ? ColorScheme.PROFIT : ColorScheme.LOSS;
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("  " + positionText)
                .right(plText)
                .leftColor(ColorScheme.TEXT_PRIMARY)
                .rightColor(plColor)
                .build());
    }
    
    private void renderTopRecommendations() {
        // Use cached recommendations if still valid
        Instant now = Instant.now();
        Duration timeSinceLastFetch = Duration.between(lastRecommendationFetch, now);
        
        if (timeSinceLastFetch.compareTo(RECOMMENDATION_CACHE_DURATION) >= 0) {
            // Cache expired, fetch new recommendations
            cachedRecommendations = recommendationEngine.generateTopRecommendations(MAX_RECOMMENDATIONS);
            lastRecommendationFetch = now;
        }
        
        List<TradingRecommendation> recommendations = cachedRecommendations;
        
        if (recommendations.isEmpty()) {
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("Top Actions")
                    .leftColor(ColorScheme.TEXT_SECONDARY)
                    .build());
            panelComponent.getChildren().add(LineComponent.builder()
                    .left("  No recommendations")
                    .leftColor(ColorScheme.TEXT_MUTED)
                    .build());
            return;
        }
        
        // Section header
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Top Actions")
                .right("Now")
                .leftColor(ColorScheme.TEXT_PRIMARY)
                .rightColor(ColorScheme.ACCENT)
                .build());
        
        // Show top recommendations
        for (int i = 0; i < Math.min(MAX_RECOMMENDATIONS, recommendations.size()); i++) {
            TradingRecommendation rec = recommendations.get(i);
            renderRecommendationLine(i + 1, rec);
        }
    }
    
    private void renderRecommendationLine(int rank, TradingRecommendation rec) {
        // Signal badge
        String badge = getSignalBadge(rec.getSignalType().name());
        
        // Recommendation text
        String recText = String.format("%d. %s %s %dx",
                rank,
                badge,
                rec.getItemName(),
                rec.getQuantity());
        
        // Price
        String priceText = PriceFormatter.formatPrice(rec.getBuyPrice());
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("  " + recText)
                .right(priceText)
                .leftColor(ColorScheme.getSignalColor(rec.getSignalType()))
                .rightColor(ColorScheme.TEXT_SECONDARY)
                .build());
        
        // Expected profit on second line
        String profitText = String.format("    +%s (%s)",
                PriceFormatter.formatGP((long) rec.getExpectedProfitGP()),
                PriceFormatter.formatPercentage(rec.getExpectedProfitPercent()));
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left(profitText)
                .leftColor(ColorScheme.PROFIT)
                .build());
    }
    
    private void renderSlotsInfo() {
        // Show GE slots availability (simplified for now)
        // In a full implementation, this would check actual GE slot usage
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("━━━━━━━━━━━━━━━━━━")
                .build());
        
        panelComponent.getChildren().add(LineComponent.builder()
                .left("GE Slots")
                .right("8 available")
                .leftColor(ColorScheme.TEXT_SECONDARY)
                .rightColor(ColorScheme.PROFIT)
                .build());
        
        // Helper text
        panelComponent.getChildren().add(LineComponent.builder()
                .left("Click sidebar for details →")
                .leftColor(ColorScheme.TEXT_MUTED)
                .build());
    }
    
    private boolean isAtGrandExchange() {
        // Check if player is at Grand Exchange
        // Grand Exchange region IDs: 12598 (Varrock GE)
        if (client.getLocalPlayer() == null) {
            return false;
        }
        
        int regionId = client.getLocalPlayer().getWorldLocation().getRegionID();
        return regionId == 12598; // Varrock Grand Exchange
    }
    
    private String getHealthDot(PositionHealth health) {
        switch (health) {
            case HEALTHY:
                return "🟢";
            case MONITOR:
                return "🟡";
            case CRITICAL:
                return "🔴";
            default:
                return "⚪";
        }
    }
    
    private String getSignalBadge(String signalType) {
        switch (signalType) {
            case "BUY":
                return "🟢";
            case "SELL":
                return "🔴";
            case "EXIT":
                return "⚠️";
            case "HOLD":
                return "🔵";
            default:
                return "⚪";
        }
    }
}

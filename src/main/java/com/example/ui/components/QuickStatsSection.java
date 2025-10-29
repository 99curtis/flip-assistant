package com.example.ui.components;

import com.example.model.FlipPosition;
import com.example.service.PositionManagerService;
import com.example.util.ColorScheme;
import com.example.util.PriceFormatter;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Quick stats dashboard showing today's performance and current status
 */
@Slf4j
public class QuickStatsSection extends JPanel {
    
    private final PositionManagerService positionManager;
    
    // Stat labels
    private JLabel profitLossLabel;
    private JLabel activePositionsLabel;
    private JLabel winRateLabel;
    private JLabel capitalInUseLabel;
    
    public QuickStatsSection(PositionManagerService positionManager) {
        this.positionManager = positionManager;
        init();
        refresh();
    }
    
    private void init() {
        setLayout(new BorderLayout());
        setBackground(ColorScheme.PANEL_BACKGROUND);
        setBorder(new EmptyBorder(0, 0, 5, 0));
        
        // Title
        JLabel titleLabel = new JLabel("Quick Stats");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 12));
        titleLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        titleLabel.setBorder(new EmptyBorder(5, 5, 5, 5));
        add(titleLabel, BorderLayout.NORTH);
        
        // Stats grid
        JPanel statsGrid = new JPanel(new GridLayout(2, 2, 5, 5));
        statsGrid.setBackground(ColorScheme.PANEL_BACKGROUND);
        statsGrid.setBorder(new EmptyBorder(0, 5, 5, 5));
        
        // Profit/Loss stat
        profitLossLabel = createStatLabel("Total P/L", "+0 gp", ColorScheme.NEUTRAL);
        statsGrid.add(createStatBox(profitLossLabel));
        
        // Active Positions stat
        activePositionsLabel = createStatLabel("Active", "0", ColorScheme.TEXT_PRIMARY);
        statsGrid.add(createStatBox(activePositionsLabel));
        
        // Win Rate stat
        winRateLabel = createStatLabel("Win Rate", "0%", ColorScheme.TEXT_PRIMARY);
        statsGrid.add(createStatBox(winRateLabel));
        
        // Capital in Use stat
        capitalInUseLabel = createStatLabel("Capital", "0", ColorScheme.TEXT_PRIMARY);
        statsGrid.add(createStatBox(capitalInUseLabel));
        
        add(statsGrid, BorderLayout.CENTER);
    }
    
    private JPanel createStatBox(JLabel valueLabel) {
        JPanel box = new JPanel(new BorderLayout());
        box.setBackground(ColorScheme.CARD_BACKGROUND);
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.BORDER_DEFAULT, 1),
                new EmptyBorder(8, 8, 8, 8)
        ));
        
        box.add(valueLabel, BorderLayout.CENTER);
        
        return box;
    }
    
    private JLabel createStatLabel(String title, String value, Color color) {
        JLabel label = new JLabel("<html><div style='text-align: center;'>"
                + "<span style='font-size: 9px; color: rgb(128,128,128);'>" + title + "</span><br>"
                + "<span style='font-size: 12px; font-weight: bold;'>" + value + "</span>"
                + "</div></html>");
        label.setForeground(color);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }
    
    /**
     * Refresh all stats with current data
     */
    public void refresh() {
        try {
            List<FlipPosition> positions = positionManager.getActivePositions();
            
            // Calculate total P/L
            long totalProfitGP = 0;
            double totalInvested = 0;
            int activeCount = positions.size();
            
            for (FlipPosition position : positions) {
                totalProfitGP += position.getCurrentProfitGP();
                totalInvested += position.getBuyPrice() * position.getQuantity();
            }
            
            double totalProfitPercent = totalInvested > 0 
                    ? (totalProfitGP / totalInvested) * 100 
                    : 0;
            
            // Update P/L
            Color profitColor = ColorScheme.getProfitLossColor(totalProfitPercent);
            updateStatLabel(profitLossLabel, "Total P/L", 
                    PriceFormatter.formatProfitLoss(totalProfitGP, totalProfitPercent), 
                    profitColor);
            
            // Update Active Positions
            updateStatLabel(activePositionsLabel, "Active", 
                    String.valueOf(activeCount), 
                    ColorScheme.TEXT_PRIMARY);
            
            // Calculate win rate (placeholder - would need historical data)
            updateStatLabel(winRateLabel, "Win Rate", 
                    "N/A", 
                    ColorScheme.TEXT_SECONDARY);
            
            // Update Capital in Use
            updateStatLabel(capitalInUseLabel, "Capital", 
                    PriceFormatter.formatGP((long) totalInvested), 
                    ColorScheme.TEXT_PRIMARY);
            
        } catch (Exception e) {
            log.error("Error refreshing quick stats", e);
        }
    }
    
    private void updateStatLabel(JLabel label, String title, String value, Color color) {
        label.setText("<html><div style='text-align: center;'>"
                + "<span style='font-size: 9px; color: rgb(128,128,128);'>" + title + "</span><br>"
                + "<span style='font-size: 12px; font-weight: bold; color: rgb("
                + color.getRed() + "," + color.getGreen() + "," + color.getBlue() + ");'>" 
                + value + "</span>"
                + "</div></html>");
    }
}

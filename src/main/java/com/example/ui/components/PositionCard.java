package com.example.ui.components;

import com.example.model.FlipPosition;
import com.example.model.enums.PositionHealth;
import com.example.service.PositionManagerService;
import com.example.util.ColorScheme;
import com.example.util.PriceFormatter;
import com.example.util.TimeFormatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Card component displaying an individual position
 */
public class PositionCard extends JPanel {
    
    private final PositionManagerService positionManager;
    private FlipPosition position;
    
    // UI Components
    private JLabel itemNameLabel;
    private JLabel profitLabel;
    private JLabel priceLabel;
    private JLabel durationLabel;
    private JPanel healthIndicator;
    private JButton exitButton;
    
    public PositionCard(FlipPosition position, PositionManagerService positionManager) {
        this.position = position;
        this.positionManager = positionManager;
        
        init();
        updateDisplay();
    }
    
    private void init() {
        setLayout(new BorderLayout(8, 5));
        setBackground(ColorScheme.CARD_BACKGROUND);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.BORDER_DEFAULT, 1),
                new EmptyBorder(8, 8, 8, 8)
        ));
        
        // Left side - Item info
        JPanel leftPanel = new JPanel(new BorderLayout(0, 3));
        leftPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        itemNameLabel = new JLabel();
        itemNameLabel.setFont(new Font("Arial", Font.BOLD, 11));
        itemNameLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        leftPanel.add(itemNameLabel, BorderLayout.NORTH);
        
        priceLabel = new JLabel();
        priceLabel.setFont(new Font("Arial", Font.PLAIN, 9));
        priceLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        leftPanel.add(priceLabel, BorderLayout.CENTER);
        
        durationLabel = new JLabel();
        durationLabel.setFont(new Font("Arial", Font.PLAIN, 9));
        durationLabel.setForeground(ColorScheme.TEXT_MUTED);
        leftPanel.add(durationLabel, BorderLayout.SOUTH);
        
        add(leftPanel, BorderLayout.WEST);
        
        // Center - Profit/Loss
        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        profitLabel = new JLabel();
        profitLabel.setFont(new Font("Arial", Font.BOLD, 11));
        profitLabel.setHorizontalAlignment(SwingConstants.CENTER);
        centerPanel.add(profitLabel, BorderLayout.CENTER);
        
        add(centerPanel, BorderLayout.CENTER);
        
        // Right side - Health indicator and exit button
        JPanel rightPanel = new JPanel(new BorderLayout(0, 5));
        rightPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        healthIndicator = new JPanel();
        healthIndicator.setPreferredSize(new Dimension(12, 12));
        healthIndicator.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 1));
        rightPanel.add(healthIndicator, BorderLayout.NORTH);
        
        exitButton = new JButton("EXIT");
        exitButton.setFont(new Font("Arial", Font.BOLD, 9));
        exitButton.setFocusPainted(false);
        exitButton.setBackground(ColorScheme.BUTTON_DANGER);
        exitButton.setForeground(ColorScheme.TEXT_PRIMARY);
        exitButton.setBorder(new EmptyBorder(3, 6, 3, 6));
        exitButton.addActionListener(e -> handleExit());
        exitButton.setVisible(false);
        rightPanel.add(exitButton, BorderLayout.SOUTH);
        
        add(rightPanel, BorderLayout.EAST);
    }
    
    /**
     * Update the position data and refresh display
     */
    public void updatePosition(FlipPosition newPosition) {
        this.position = newPosition;
        updateDisplay();
    }
    
    private void updateDisplay() {
        // Update item name and quantity
        itemNameLabel.setText(PriceFormatter.formatQuantity(
                position.getQuantity(), 
                position.getItemName()));
        
        // Update price info
        priceLabel.setText(String.format("Entry: %s | Current: %s",
                PriceFormatter.formatPrice(position.getBuyPrice()),
                PriceFormatter.formatPrice(position.getCurrentMarketPrice())));
        
        // Update duration
        durationLabel.setText(TimeFormatter.formatHoldDuration(position.getPositionOpenedAt()));
        
        // Update profit/loss
        double profitGP = position.getCurrentProfitGP();
        double profitPercent = position.getCurrentProfitPercent();
        Color profitColor = ColorScheme.getProfitLossColor(profitPercent);
        
        profitLabel.setText(PriceFormatter.formatProfitLoss((long) profitGP, profitPercent));
        profitLabel.setForeground(profitColor);
        
        // Update health indicator
        PositionHealth health = position.getHealth();
        if (health != null) {
            Color healthColor = ColorScheme.getHealthColor(health);
            healthIndicator.setBackground(healthColor);
            healthIndicator.setToolTipText(health.toString());
            
            // Show exit button if critical
            exitButton.setVisible(health == PositionHealth.CRITICAL);
        }
        
        repaint();
    }
    
    private void handleExit() {
        String message = String.format(
                "<html><b>%s</b><br><br>" +
                "Buy: %,d gp<br>" +
                "Current: %,d gp<br>" +
                "Qty: %d<br><br>" +
                "<b>P/L: %.1f%% (%+,d gp)</b></html>",
                position.getItemName(),
                position.getBuyPrice(),
                position.getCurrentMarketPrice(),
                position.getQuantity(),
                position.getCurrentProfitPercent(),
                (long)position.getCurrentProfitGP()
        );
        
        int result = JOptionPane.showConfirmDialog(
                this,
                message,
                "Exit Position?",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        
        if (result == JOptionPane.YES_OPTION) {
            positionManager.forceExitPosition(position.getItemId(), "User exit");
        }
    }
}

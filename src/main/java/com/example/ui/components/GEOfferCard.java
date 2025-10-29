package com.example.ui.components;

import com.example.model.GEOffer;
import com.example.model.enums.GEOfferType;
import com.example.service.GEOfferTrackingService;
import com.example.util.ColorScheme;
import com.example.util.PriceFormatter;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Card displaying a single GE offer with quick flip information
 */
@Slf4j
public class GEOfferCard extends JPanel {
    
    private final GEOffer offer;
    private final GEOfferTrackingService offerTrackingService;
    
    public GEOfferCard(GEOffer offer, GEOfferTrackingService offerTrackingService) {
        this.offer = offer;
        this.offerTrackingService = offerTrackingService;
        
        setLayout(new BorderLayout(5, 5));
        setBackground(ColorScheme.CARD_BACKGROUND);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(
                        offer.isNeedsAdjustment() ? ColorScheme.MONITOR : ColorScheme.BORDER_DEFAULT, 1),
                new EmptyBorder(8, 8, 8, 8)
        ));
        
        // Main content
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        // Header: Item name + Type badge
        mainPanel.add(createHeader());
        mainPanel.add(Box.createVerticalStrut(5));
        
        // Offer details
        mainPanel.add(createOfferDetails());
        mainPanel.add(Box.createVerticalStrut(5));
        
        // Progress bar
        mainPanel.add(createProgressBar());
        mainPanel.add(Box.createVerticalStrut(5));
        
        // Time indicator
        mainPanel.add(createTimeIndicator());
        
        // Adjustment section (if needed)
        if (offer.isNeedsAdjustment()) {
            mainPanel.add(Box.createVerticalStrut(8));
            mainPanel.add(createAdjustmentSection());
        }
        
        add(mainPanel, BorderLayout.CENTER);
    }
    
    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ColorScheme.CARD_BACKGROUND);
        
        // Item name
        JLabel nameLabel = new JLabel(offer.getItemName());
        nameLabel.setFont(new Font("Arial", Font.BOLD, 11));
        nameLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        header.add(nameLabel, BorderLayout.WEST);
        
        // Type badge
        JLabel typeLabel = new JLabel(offer.getOfferType() == GEOfferType.BUY ? "BUY" : "SELL");
        typeLabel.setFont(new Font("Arial", Font.BOLD, 9));
        typeLabel.setForeground(Color.WHITE);
        typeLabel.setBackground(offer.getOfferType() == GEOfferType.BUY 
                ? ColorScheme.BUY_SIGNAL 
                : ColorScheme.SELL_SIGNAL);
        typeLabel.setOpaque(true);
        typeLabel.setBorder(new EmptyBorder(2, 6, 2, 6));
        header.add(typeLabel, BorderLayout.EAST);
        
        return header;
    }
    
    private JPanel createOfferDetails() {
        JPanel details = new JPanel();
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
        details.setBackground(ColorScheme.CARD_BACKGROUND);
        
        // Price
        JLabel priceLabel = new JLabel(String.format("Price: %s gp", 
                PriceFormatter.formatPrice(offer.getPricePerItem())));
        priceLabel.setFont(new Font("Arial", Font.PLAIN, 10));
        priceLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        details.add(priceLabel);
        
        // Quantity
        JLabel qtyLabel = new JLabel(String.format("Quantity: %d / %d",
                offer.getQuantityTraded(), offer.getTotalQuantity()));
        qtyLabel.setFont(new Font("Arial", Font.PLAIN, 10));
        qtyLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        details.add(qtyLabel);
        
        // Market comparison (if available)
        if (offer.getCurrentMarketPrice() > 0) {
            long priceDiff = offer.getOfferType() == GEOfferType.BUY
                    ? offer.getCurrentMarketPrice() - offer.getPricePerItem()
                    : offer.getPricePerItem() - offer.getCurrentMarketPrice();
            
            String comparison = String.format("Market: %s gp (%s%s)",
                    PriceFormatter.formatPrice(offer.getCurrentMarketPrice()),
                    priceDiff > 0 ? "+" : "",
                    PriceFormatter.formatPrice(priceDiff));
            
            JLabel marketLabel = new JLabel(comparison);
            marketLabel.setFont(new Font("Arial", Font.PLAIN, 9));
            marketLabel.setForeground(priceDiff > 0 ? ColorScheme.PROFIT : ColorScheme.LOSS);
            details.add(marketLabel);
        }
        
        return details;
    }
    
    private JPanel createProgressBar() {
        JPanel progressPanel = new JPanel(new BorderLayout());
        progressPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setValue((int) offer.getProgressPercent());
        progressBar.setStringPainted(true);
        progressBar.setString(String.format("%.1f%%", offer.getProgressPercent()));
        progressBar.setPreferredSize(new Dimension(0, 15));
        
        // Color based on progress
        if (offer.getProgressPercent() < 25) {
            progressBar.setForeground(ColorScheme.LOSS);
        } else if (offer.getProgressPercent() < 75) {
            progressBar.setForeground(ColorScheme.MONITOR);
        } else {
            progressBar.setForeground(ColorScheme.PROFIT);
        }
        
        progressPanel.add(progressBar, BorderLayout.CENTER);
        return progressPanel;
    }
    
    private JPanel createTimeIndicator() {
        JPanel timePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        timePanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        long minutes = offer.getMinutesSincePlaced();
        String timeText = formatTime(minutes);
        
        JLabel timeLabel = new JLabel(timeText);
        timeLabel.setFont(new Font("Arial", Font.PLAIN, 10));
        timeLabel.setForeground(minutes >= 5 ? ColorScheme.MONITOR : ColorScheme.TEXT_MUTED);
        
        timePanel.add(timeLabel);
        return timePanel;
    }
    
    private JPanel createAdjustmentSection() {
        JPanel adjustPanel = new JPanel();
        adjustPanel.setLayout(new BoxLayout(adjustPanel, BoxLayout.Y_AXIS));
        adjustPanel.setBackground(new Color(255, 243, 205));
        adjustPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.MONITOR, 1),
                new EmptyBorder(5, 5, 5, 5)
        ));
        
        // Warning message
        JLabel warningLabel = new JLabel("Offer may need adjustment");
        warningLabel.setFont(new Font("Arial", Font.BOLD, 10));
        warningLabel.setForeground(new Color(150, 100, 0));
        adjustPanel.add(warningLabel);
        
        // Suggested price
        long suggestedPrice = offerTrackingService.getSuggestedAdjustedPrice(offer);
        JLabel suggestionLabel = new JLabel(String.format("Suggested: %s gp",
                PriceFormatter.formatPrice(suggestedPrice)));
        suggestionLabel.setFont(new Font("Arial", Font.PLAIN, 9));
        suggestionLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        adjustPanel.add(suggestionLabel);
        
        adjustPanel.add(Box.createVerticalStrut(3));
        
        // Action button
        JButton adjustButton = new JButton("View Suggestion");
        adjustButton.setFont(new Font("Arial", Font.BOLD, 9));
        adjustButton.setForeground(Color.WHITE);
        adjustButton.setBackground(ColorScheme.MONITOR);
        adjustButton.setFocusPainted(false);
        adjustButton.setBorder(new EmptyBorder(3, 8, 3, 8));
        adjustButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        adjustButton.addActionListener(e -> handleAdjustment());
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        buttonPanel.setBackground(new Color(255, 243, 205));
        buttonPanel.add(adjustButton);
        adjustPanel.add(buttonPanel);
        
        return adjustPanel;
    }
    
    private void handleAdjustment() {
        long suggestedPrice = offerTrackingService.getSuggestedAdjustedPrice(offer);
        
        String message = String.format(
                "%s - %s\n\nCurrent: %s gp\nSuggested: %s gp\nDifference: %s gp (%s%.1f%%)",
                offer.getItemName(),
                offer.getOfferType() == GEOfferType.BUY ? "BUY" : "SELL",
                PriceFormatter.formatPrice(offer.getPricePerItem()),
                PriceFormatter.formatPrice(suggestedPrice),
                PriceFormatter.formatPrice(Math.abs(suggestedPrice - offer.getPricePerItem())),
                suggestedPrice > offer.getPricePerItem() ? "+" : "",
                ((suggestedPrice - offer.getPricePerItem()) * 100.0) / offer.getPricePerItem()
        );
        
        JOptionPane.showMessageDialog(
                this,
                message,
                "Suggested Adjustment",
                JOptionPane.INFORMATION_MESSAGE
        );
    }
    
    private String formatTime(long minutes) {
        if (minutes == 0) {
            return "Just now";
        } else if (minutes == 1) {
            return "1 minute ago";
        } else if (minutes < 60) {
            return minutes + " minutes ago";
        } else {
            long hours = minutes / 60;
            long remainingMinutes = minutes % 60;
            return hours + "h " + remainingMinutes + "m ago";
        }
    }
}

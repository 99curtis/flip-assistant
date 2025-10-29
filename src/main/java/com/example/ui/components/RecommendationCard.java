package com.example.ui.components;

import com.example.model.TradingRecommendation;
import com.example.model.enums.SignalType;
import com.example.ui.dialogs.TradingRecommendationDialog;
import com.example.util.ColorScheme;
import com.example.util.PriceFormatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Card component displaying a trading recommendation
 */
public class RecommendationCard extends JPanel {
    
    private final TradingRecommendation recommendation;
    
    public RecommendationCard(TradingRecommendation recommendation) {
        this.recommendation = recommendation;
        init();
    }
    
    private void init() {
        setLayout(new BorderLayout(6, 3));
        setBackground(ColorScheme.CARD_BACKGROUND);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.getSignalColor(recommendation.getSignalType()), 2),
                new EmptyBorder(6, 6, 6, 6)
        ));
        
        // Top section - Signal badge and item name
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        JLabel signalBadge = createSignalBadge(recommendation.getSignalType());
        topPanel.add(signalBadge, BorderLayout.WEST);
        
        JLabel itemLabel = new JLabel(recommendation.getItemName());
        itemLabel.setFont(new Font("Arial", Font.BOLD, 11));
        itemLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        itemLabel.setBorder(new EmptyBorder(0, 6, 0, 0));
        topPanel.add(itemLabel, BorderLayout.CENTER);
        
        add(topPanel, BorderLayout.NORTH);
        
        // Center section - Details
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        // Directive (e.g., "BUY 150x at 2,450 gp")
        String directive = String.format("%s %dx @ %s",
                recommendation.getSignalType(),
                recommendation.getQuantity(),
                PriceFormatter.formatPrice(recommendation.getBuyPrice()));
        JLabel directiveLabel = new JLabel(directive);
        directiveLabel.setFont(new Font("Arial", Font.BOLD, 10));
        directiveLabel.setForeground(ColorScheme.getSignalColor(recommendation.getSignalType()));
        centerPanel.add(directiveLabel);
        centerPanel.add(Box.createVerticalStrut(2));
        
        // Expected profit
        String profitText = String.format("Expected: %s (%s)",
                PriceFormatter.formatGP((long) recommendation.getExpectedProfitGP()),
                PriceFormatter.formatPercentage(recommendation.getExpectedProfitPercent()));
        JLabel profitLabel = new JLabel(profitText);
        profitLabel.setFont(new Font("Arial", Font.PLAIN, 9));
        profitLabel.setForeground(ColorScheme.PROFIT);
        centerPanel.add(profitLabel);
        centerPanel.add(Box.createVerticalStrut(2));
        
        // Capital required
        JLabel capitalLabel = new JLabel(PriceFormatter.formatCapital(recommendation.getCapitalRequired()));
        capitalLabel.setFont(new Font("Arial", Font.PLAIN, 9));
        capitalLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        centerPanel.add(capitalLabel);
        
        add(centerPanel, BorderLayout.CENTER);
        
        // Bottom section - Confidence, Risk, and Button
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        bottomPanel.setBorder(new EmptyBorder(3, 0, 0, 0));
        
        JPanel statsPanel = new JPanel(new GridLayout(1, 2, 3, 0));
        statsPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        // Confidence
        JLabel confidenceLabel = new JLabel(
                "Conf: " + PriceFormatter.formatConfidence(recommendation.getConfidenceScore()),
                SwingConstants.LEFT);
        confidenceLabel.setFont(new Font("Arial", Font.PLAIN, 8));
        confidenceLabel.setForeground(ColorScheme.getConfidenceColor(recommendation.getConfidenceScore()));
        statsPanel.add(confidenceLabel);
        
        // Risk
        JLabel riskLabel = new JLabel(
                "Risk: " + recommendation.getRiskLevel().toString(),
                SwingConstants.LEFT);
        riskLabel.setFont(new Font("Arial", Font.PLAIN, 8));
        riskLabel.setForeground(ColorScheme.getRiskColor(recommendation.getRiskLevel()));
        statsPanel.add(riskLabel);
        
        bottomPanel.add(statsPanel, BorderLayout.WEST);
        
        // Action button
        JButton actionButton = new JButton("Details");
        actionButton.setFont(new Font("Arial", Font.PLAIN, 9));
        actionButton.setBackground(ColorScheme.ACCENT);
        actionButton.setForeground(Color.WHITE);
        actionButton.setBorder(new EmptyBorder(3, 8, 3, 8));
        actionButton.setFocusPainted(false);
        actionButton.addActionListener(e -> openDetailDialog());
        bottomPanel.add(actionButton, BorderLayout.EAST);
        
        add(bottomPanel, BorderLayout.SOUTH);
        
        // Add hover effect
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
                topPanel.setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
                centerPanel.setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
                bottomPanel.setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
                statsPanel.setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
            }
            
            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                setBackground(ColorScheme.CARD_BACKGROUND);
                topPanel.setBackground(ColorScheme.CARD_BACKGROUND);
                centerPanel.setBackground(ColorScheme.CARD_BACKGROUND);
                bottomPanel.setBackground(ColorScheme.CARD_BACKGROUND);
                statsPanel.setBackground(ColorScheme.CARD_BACKGROUND);
            }
        });
    }
    
    private void openDetailDialog() {
        Frame parentFrame = (Frame) SwingUtilities.getWindowAncestor(this);
        
        TradingRecommendationDialog dialog = new TradingRecommendationDialog(parentFrame, recommendation);
        dialog.showDialog();
    }
    
    private JLabel createSignalBadge(SignalType type) {
        String badgeText = "";
        
        switch (type) {
            case BUY:
                badgeText = "BUY";
                break;
            case SELL:
                badgeText = "SELL";
                break;
            case EXIT:
                badgeText = "EXIT";
                break;
            case HOLD:
                badgeText = "HOLD";
                break;
        }
        
        JLabel badge = new JLabel(badgeText);
        badge.setFont(new Font("Arial", Font.BOLD, 10));
        badge.setForeground(ColorScheme.getSignalColor(type));
        badge.setOpaque(true);
        badge.setBackground(ColorScheme.getSignalColor(type));
        badge.setForeground(Color.WHITE);
        badge.setBorder(new EmptyBorder(2, 6, 2, 6));
        return badge;
    }
}

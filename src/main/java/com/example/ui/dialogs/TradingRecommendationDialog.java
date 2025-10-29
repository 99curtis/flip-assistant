package com.example.ui.dialogs;

import com.example.model.TradingRecommendation;
import com.example.util.ColorScheme;
import com.example.util.PriceFormatter;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.Instant;

/**
 * Dialog showing detailed trading recommendation with step-by-step guide
 */
@Slf4j
public class TradingRecommendationDialog extends JDialog {
    
    private final TradingRecommendation recommendation;
    
    public TradingRecommendationDialog(Frame parent, TradingRecommendation recommendation) {
        super(parent, "Trading Recommendation: " + recommendation.getItemName(), true);
        this.recommendation = recommendation;
        
        init();
    }
    
    private void init() {
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(ColorScheme.PANEL_BACKGROUND);
        
        // Header - Signal badge and item name
        JPanel headerPanel = createHeaderPanel();
        add(headerPanel, BorderLayout.NORTH);
        
        // Center - Content with tabs
        JTabbedPane tabbedPane = createContentTabs();
        add(tabbedPane, BorderLayout.CENTER);
        
        // Bottom - Action buttons
        JPanel buttonPanel = createButtonPanel();
        add(buttonPanel, BorderLayout.SOUTH);
        
        // Dialog settings
        setSize(600, 500);
        setLocationRelativeTo(getParent());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }
    
    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 5));
        panel.setBackground(ColorScheme.CARD_BACKGROUND);
        panel.setBorder(new EmptyBorder(15, 15, 15, 15));
        
        // Signal badge
        JLabel signalLabel = new JLabel(getSignalBadge());
        signalLabel.setFont(new Font("Arial", Font.BOLD, 18));
        signalLabel.setForeground(ColorScheme.getSignalColor(recommendation.getSignalType()));
        panel.add(signalLabel, BorderLayout.WEST);
        
        // Item info
        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        JLabel itemLabel = new JLabel(recommendation.getItemName());
        itemLabel.setFont(new Font("Arial", Font.BOLD, 16));
        itemLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        infoPanel.add(itemLabel);
        
        JLabel directiveLabel = new JLabel(String.format("%s %dx at %s",
                recommendation.getSignalType(),
                recommendation.getQuantity(),
                PriceFormatter.formatPrice(recommendation.getBuyPrice())));
        directiveLabel.setFont(new Font("Arial", Font.PLAIN, 12));
        directiveLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        infoPanel.add(directiveLabel);
        
        panel.add(infoPanel, BorderLayout.CENTER);
        
        // Confidence/Risk badges
        JPanel badgePanel = new JPanel();
        badgePanel.setLayout(new BoxLayout(badgePanel, BoxLayout.Y_AXIS));
        badgePanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        JLabel confLabel = new JLabel(PriceFormatter.formatConfidence(recommendation.getConfidenceScore()));
        confLabel.setForeground(ColorScheme.getConfidenceColor(recommendation.getConfidenceScore()));
        confLabel.setFont(new Font("Arial", Font.BOLD, 11));
        badgePanel.add(confLabel);
        
        JLabel riskLabel = new JLabel(recommendation.getRiskLevel() + " Risk");
        riskLabel.setForeground(ColorScheme.getRiskColor(recommendation.getRiskLevel()));
        riskLabel.setFont(new Font("Arial", Font.BOLD, 11));
        badgePanel.add(riskLabel);
        
        panel.add(badgePanel, BorderLayout.EAST);
        
        return panel;
    }
    
    private JTabbedPane createContentTabs() {
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setBackground(ColorScheme.PANEL_BACKGROUND);
        
        // Tab 1: Market Data
        JPanel marketPanel = createMarketDataTab();
        tabbedPane.addTab("Market Data", marketPanel);
        
        // Tab 2: Analysis
        JPanel analysisPanel = createAnalysisTab();
        tabbedPane.addTab("Analysis", analysisPanel);
        
        return tabbedPane;
    }
    
    private JPanel createMarketDataTab() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(ColorScheme.PANEL_BACKGROUND);
        panel.setBorder(new EmptyBorder(15, 15, 15, 15));
        
        JLabel title = new JLabel("Real-time Market Data (OSRS Wiki)");
        title.setFont(new Font("Arial", Font.BOLD, 14));
        title.setForeground(ColorScheme.TEXT_PRIMARY);
        panel.add(title);
        
        panel.add(Box.createVerticalStrut(15));
        
        // Instant Buy Price
        addInfoRow(panel, "Instant Buy Price:", 
                PriceFormatter.formatPrice(recommendation.getBuyPrice()),
                ColorScheme.BUY_SIGNAL);
        
        // Last Buy Time
        String buyTimeAgo = formatTimeAgo(recommendation.getLastBuyTime());
        addInfoRow(panel, "  Last Updated:", 
                buyTimeAgo,
                ColorScheme.TEXT_SECONDARY);
        
        panel.add(Box.createVerticalStrut(5));
        
        // Instant Sell Price
        addInfoRow(panel, "Instant Sell Price:", 
                PriceFormatter.formatPrice(recommendation.getSellPrice()),
                ColorScheme.SELL_SIGNAL);
        
        // Last Sell Time
        String sellTimeAgo = formatTimeAgo(recommendation.getLastSellTime());
        addInfoRow(panel, "  Last Updated:", 
                sellTimeAgo,
                ColorScheme.TEXT_SECONDARY);
        
        // Margin
        long margin = recommendation.getSellPrice() - recommendation.getBuyPrice();
        addInfoRow(panel, "Margin:", 
                String.format("%s (%s)",
                        PriceFormatter.formatGP(margin),
                        PriceFormatter.formatPercentage(recommendation.getExpectedProfitPercent())),
                ColorScheme.PROFIT);
        
        panel.add(Box.createVerticalStrut(10));
        addSeparator(panel);
        panel.add(Box.createVerticalStrut(10));
        
        // Daily Volume
        String volumeText = recommendation.getDailyVolume() > 0 ? 
                PriceFormatter.formatGP(recommendation.getDailyVolume()) : "Unknown";
        addInfoRow(panel, "Daily Volume:", 
                volumeText,
                ColorScheme.TEXT_PRIMARY);
        
        // Buy Limit (GE Limit)
        String limitText = recommendation.getGeLimit() > 0 ? 
                String.valueOf(recommendation.getGeLimit()) : "Unknown";
        addInfoRow(panel, "GE Buy Limit:", 
                limitText,
                ColorScheme.TEXT_PRIMARY);
        
        panel.add(Box.createVerticalStrut(10));
        addSeparator(panel);
        panel.add(Box.createVerticalStrut(10));
        
        // Trade Information
        JLabel tradeTitle = new JLabel("Recommended Trade:");
        tradeTitle.setFont(new Font("Arial", Font.BOLD, 12));
        tradeTitle.setForeground(ColorScheme.TEXT_PRIMARY);
        panel.add(tradeTitle);
        
        panel.add(Box.createVerticalStrut(10));
        
        // Quantity
        addInfoRow(panel, "Quantity:", 
                String.valueOf(recommendation.getQuantity()) + "x",
                ColorScheme.TEXT_PRIMARY);
        
        // Capital Required
        addInfoRow(panel, "Capital Required:", 
                PriceFormatter.formatGP(recommendation.getCapitalRequired()),
                ColorScheme.TEXT_PRIMARY);
        
        // Expected Profit
        addInfoRow(panel, "Expected Profit:", 
                String.format("%s (%s)",
                        PriceFormatter.formatGP((long) recommendation.getExpectedProfitGP()),
                        PriceFormatter.formatPercentage(recommendation.getExpectedProfitPercent())),
                ColorScheme.PROFIT);
        
        panel.add(Box.createVerticalStrut(15));
        
        // Reasoning
        JLabel reasoningTitle = new JLabel("Reasoning:");
        reasoningTitle.setFont(new Font("Arial", Font.BOLD, 12));
        reasoningTitle.setForeground(ColorScheme.TEXT_PRIMARY);
        panel.add(reasoningTitle);
        
        JTextArea reasoningArea = new JTextArea(recommendation.getReasoning() != null ? 
                recommendation.getReasoning() : "Market analysis indicates favorable conditions.");
        reasoningArea.setEditable(false);
        reasoningArea.setLineWrap(true);
        reasoningArea.setWrapStyleWord(true);
        reasoningArea.setBackground(ColorScheme.CARD_BACKGROUND);
        reasoningArea.setForeground(ColorScheme.TEXT_SECONDARY);
        reasoningArea.setFont(new Font("Arial", Font.PLAIN, 11));
        reasoningArea.setBorder(new EmptyBorder(10, 10, 10, 10));
        panel.add(reasoningArea);
        
        return panel;
    }
    
    private JPanel createAnalysisTab() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(ColorScheme.PANEL_BACKGROUND);
        panel.setBorder(new EmptyBorder(15, 15, 15, 15));
        
        JLabel title = new JLabel("Market Analysis");
        title.setFont(new Font("Arial", Font.BOLD, 14));
        title.setForeground(ColorScheme.TEXT_PRIMARY);
        panel.add(title);
        
        panel.add(Box.createVerticalStrut(15));
        
        // Confidence Breakdown
        addInfoRow(panel, "Confidence Score:", 
                PriceFormatter.formatConfidence(recommendation.getConfidenceScore()),
                ColorScheme.getConfidenceColor(recommendation.getConfidenceScore()));
        
        // Risk Assessment
        addInfoRow(panel, "Risk Level:", 
                recommendation.getRiskLevel().toString(),
                ColorScheme.getRiskColor(recommendation.getRiskLevel()));
        
        // Risk-Reward Ratio
        addInfoRow(panel, "Risk-Reward Ratio:", 
                String.format("%.2f", recommendation.getRiskRewardRatio()),
                ColorScheme.TEXT_PRIMARY);
        
        // Market Ranking
        addInfoRow(panel, "Ranking:", 
                String.format("#%d (Score: %.1f)", 
                        recommendation.getRank(), 
                        recommendation.getRankingScore()),
                ColorScheme.TEXT_PRIMARY);
        
        // Time Window
        addInfoRow(panel, "Time Window:", 
                recommendation.getTimeWindow(),
                ColorScheme.TEXT_PRIMARY);
        
        panel.add(Box.createVerticalStrut(15));
        
        // Note
        JTextArea noteArea = new JTextArea(
                "Note: This analysis is based on current market conditions and historical data. " +
                "Market conditions can change rapidly. Always monitor your positions and follow " +
                "risk management principles to limit potential losses.");
        noteArea.setEditable(false);
        noteArea.setLineWrap(true);
        noteArea.setWrapStyleWord(true);
        noteArea.setBackground(ColorScheme.CARD_BACKGROUND);
        noteArea.setForeground(ColorScheme.TEXT_MUTED);
        noteArea.setFont(new Font("Arial", Font.ITALIC, 10));
        noteArea.setBorder(new EmptyBorder(10, 10, 10, 10));
        panel.add(noteArea);
        
        return panel;
    }
    
    private void addSeparator(JPanel panel) {
        JSeparator separator = new JSeparator();
        separator.setForeground(ColorScheme.BORDER_DEFAULT);
        separator.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        panel.add(separator);
    }
    
    private void addInfoRow(JPanel panel, String label, String value, Color valueColor) {
        JPanel rowPanel = new JPanel(new BorderLayout());
        rowPanel.setBackground(ColorScheme.PANEL_BACKGROUND);
        rowPanel.setBorder(new EmptyBorder(5, 0, 5, 0));
        rowPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        
        JLabel labelComp = new JLabel(label);
        labelComp.setFont(new Font("Arial", Font.PLAIN, 11));
        labelComp.setForeground(ColorScheme.TEXT_SECONDARY);
        rowPanel.add(labelComp, BorderLayout.WEST);
        
        JLabel valueComp = new JLabel(value);
        valueComp.setFont(new Font("Arial", Font.BOLD, 11));
        valueComp.setForeground(valueColor);
        rowPanel.add(valueComp, BorderLayout.EAST);
        
        panel.add(rowPanel);
    }
    
    /**
     * Format timestamp as "X seconds/minutes/hours ago"
     */
    private String formatTimeAgo(Instant timestamp) {
        if (timestamp == null) {
            return "Unknown";
        }
        
        long seconds = java.time.Duration.between(timestamp, Instant.now()).getSeconds();
        
        if (seconds < 60) {
            return seconds + " seconds ago";
        } else if (seconds < 3600) {
            long minutes = seconds / 60;
            return minutes + " minute" + (minutes != 1 ? "s" : "") + " ago";
        } else if (seconds < 86400) {
            long hours = seconds / 3600;
            return hours + " hour" + (hours != 1 ? "s" : "") + " ago";
        } else {
            long days = seconds / 86400;
            return days + " day" + (days != 1 ? "s" : "") + " ago";
        }
    }
    
    private JPanel createButtonPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        panel.setBackground(ColorScheme.PANEL_BACKGROUND);
        panel.setBorder(new EmptyBorder(0, 15, 10, 15));
        
        // Close button
        JButton closeButton = new JButton("Close");
        closeButton.setFont(new Font("Arial", Font.PLAIN, 11));
        closeButton.setFocusPainted(false);
        closeButton.setBackground(ColorScheme.PANEL_BACKGROUND);
        closeButton.setForeground(ColorScheme.TEXT_SECONDARY);
        closeButton.setBorder(new EmptyBorder(8, 15, 8, 15));
        closeButton.addActionListener(e -> dispose());
        panel.add(closeButton);
        
        return panel;
    }
    
    private String getSignalBadge() {
        switch (recommendation.getSignalType()) {
            case BUY:
                return "BUY";
            case SELL:
                return "SELL";
            case EXIT:
                return "EXIT";
            case HOLD:
                return "HOLD";
            default:
                return "SIGNAL";
        }
    }
    
    /**
     * Show the dialog
     */
    public void showDialog() {
        setVisible(true);
    }
}

package com.example.ui.dialog;

import com.example.model.TradingRecommendation;
import com.example.model.enums.RiskLevel;
import com.example.service.CapitalManagementService;
import com.example.util.ColorScheme;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import java.awt.*;

/**
 * Dialog that requires user acknowledgment before executing high-risk trades
 * Shows risk warnings and requires explicit confirmation
 */
@Slf4j
public class RiskAcknowledgmentDialog extends JDialog {
    
    private boolean acknowledged = false;
    private final TradingRecommendation recommendation;
    private final CapitalManagementService.RiskCheckResult riskCheck;
    
    public RiskAcknowledgmentDialog(Frame parent, TradingRecommendation recommendation,
                                   CapitalManagementService.RiskCheckResult riskCheck) {
        super(parent, "⚠️ Risk Acknowledgment Required", true);
        this.recommendation = recommendation;
        this.riskCheck = riskCheck;
        
        initializeUI();
    }
    
    private void initializeUI() {
        setLayout(new BorderLayout(10, 10));
        setPreferredSize(new Dimension(500, 600));
        
        // Header panel with warning
        add(createHeaderPanel(), BorderLayout.NORTH);
        
        // Content panel with risk details
        add(createContentPanel(), BorderLayout.CENTER);
        
        // Button panel
        add(createButtonPanel(), BorderLayout.SOUTH);
        
        pack();
        setLocationRelativeTo(getParent());
    }
    
    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(ColorScheme.PANEL_BACKGROUND);
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        
        // Warning icon and title
        JLabel iconLabel = new JLabel("⚠️");
        iconLabel.setFont(new Font("Dialog", Font.BOLD, 48));
        iconLabel.setForeground(Color.ORANGE);
        
        JLabel titleLabel = new JLabel("HIGH RISK TRADE");
        titleLabel.setFont(new Font("Dialog", Font.BOLD, 24));
        titleLabel.setForeground(Color.ORANGE);
        
        JTextArea warningText = new JTextArea(
                "This trade has been flagged as high-risk. Please review the " +
                "risk factors below carefully before proceeding."
        );
        warningText.setWrapStyleWord(true);
        warningText.setLineWrap(true);
        warningText.setEditable(false);
        warningText.setOpaque(false);
        warningText.setForeground(Color.LIGHT_GRAY);
        warningText.setFont(new Font("Dialog", Font.PLAIN, 12));
        
        JPanel textPanel = new JPanel(new BorderLayout(5, 5));
        textPanel.setOpaque(false);
        textPanel.add(titleLabel, BorderLayout.NORTH);
        textPanel.add(warningText, BorderLayout.CENTER);
        
        panel.add(iconLabel, BorderLayout.WEST);
        panel.add(textPanel, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createContentPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(ColorScheme.CARD_BACKGROUND);
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        
        // Trade details
        panel.add(createSectionLabel("Trade Details"));
        panel.add(Box.createVerticalStrut(10));
        panel.add(createDetailRow("Item:", recommendation.getItemName()));
        panel.add(createDetailRow("Action:", recommendation.getSignalType().toString()));
        panel.add(createDetailRow("Quantity:", String.valueOf(recommendation.getQuantity())));
        panel.add(createDetailRow("Price:", String.format("%,d gp", recommendation.getBuyPrice())));
        panel.add(createDetailRow("Capital Required:", 
                String.format("%,d gp", recommendation.getCapitalRequired())));
        
        panel.add(Box.createVerticalStrut(20));
        
        // Risk factors
        panel.add(createSectionLabel("Risk Factors"));
        panel.add(Box.createVerticalStrut(10));
        panel.add(createRiskFactorPanel());
        
        panel.add(Box.createVerticalStrut(20));
        
        // Risk check warnings
        if (riskCheck.hasWarnings()) {
            panel.add(createSectionLabel("Warnings"));
            panel.add(Box.createVerticalStrut(10));
            panel.add(createWarningsPanel());
            panel.add(Box.createVerticalStrut(20));
        }
        
        // Acknowledgment checkbox
        panel.add(createAcknowledgmentPanel());
        
        return panel;
    }
    
    private JLabel createSectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Dialog", Font.BOLD, 14));
        label.setForeground(Color.WHITE);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }
    
    private JPanel createDetailRow(String label, String value) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        JLabel labelComp = new JLabel(label);
        labelComp.setForeground(Color.LIGHT_GRAY);
        labelComp.setFont(new Font("Dialog", Font.PLAIN, 12));
        labelComp.setPreferredSize(new Dimension(150, 20));
        
        JLabel valueComp = new JLabel(value);
        valueComp.setForeground(Color.WHITE);
        valueComp.setFont(new Font("Dialog", Font.BOLD, 12));
        
        panel.add(labelComp);
        panel.add(valueComp);
        
        return panel;
    }
    
    private JPanel createRiskFactorPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        // Risk level
        Color riskColor = getRiskColor(recommendation.getRiskLevel());
        panel.add(createRiskFactor("Risk Level:", 
                recommendation.getRiskLevel().toString(), riskColor));
        
        // Risk score
        panel.add(createRiskFactor("Risk Score:", 
                recommendation.getRiskScore() + "/100", 
                recommendation.getRiskScore() > 70 ? Color.RED : Color.ORANGE));
        
        // Confidence
        panel.add(createRiskFactor("Confidence:", 
                recommendation.getConfidenceScore() + "%", 
                recommendation.getConfidenceScore() < 50 ? Color.RED : Color.ORANGE));
        
        // Risk/Reward ratio
        panel.add(createRiskFactor("Risk/Reward Ratio:", 
                String.format("%.2f", recommendation.getRiskRewardRatio()),
                recommendation.getRiskRewardRatio() < 2.0 ? Color.RED : Color.ORANGE));
        
        return panel;
    }
    
    private JPanel createRiskFactor(String label, String value, Color valueColor) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 5));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        JLabel labelComp = new JLabel("• " + label);
        labelComp.setForeground(Color.LIGHT_GRAY);
        labelComp.setFont(new Font("Dialog", Font.PLAIN, 12));
        labelComp.setPreferredSize(new Dimension(150, 20));
        
        JLabel valueComp = new JLabel(value);
        valueComp.setForeground(valueColor);
        valueComp.setFont(new Font("Dialog", Font.BOLD, 12));
        
        panel.add(labelComp);
        panel.add(valueComp);
        
        return panel;
    }
    
    private JPanel createWarningsPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(new Color(139, 0, 0, 30)); // Dark red background
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.RED, 1),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)
        ));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        JTextArea warningsText = new JTextArea(riskCheck.warnings);
        warningsText.setWrapStyleWord(true);
        warningsText.setLineWrap(true);
        warningsText.setEditable(false);
        warningsText.setOpaque(false);
        warningsText.setForeground(Color.ORANGE);
        warningsText.setFont(new Font("Dialog", Font.PLAIN, 11));
        
        panel.add(warningsText);
        
        return panel;
    }
    
    private JPanel createAcknowledgmentPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.ORANGE, 2),
                BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));
        
        JCheckBox acknowledgeCheck = new JCheckBox(
                "<html><b>I acknowledge the risks and want to proceed with this trade</b></html>"
        );
        acknowledgeCheck.setOpaque(false);
        acknowledgeCheck.setForeground(Color.WHITE);
        acknowledgeCheck.setFont(new Font("Dialog", Font.PLAIN, 12));
        
        JTextArea disclaimerText = new JTextArea(
                "By checking this box, you acknowledge that:\n" +
                "• This is a high-risk trade that may result in significant losses\n" +
                "• You understand the risk factors presented above\n" +
                "• You accept full responsibility for this trading decision\n" +
                "• The plugin is providing analysis only, not financial advice"
        );
        disclaimerText.setWrapStyleWord(true);
        disclaimerText.setLineWrap(true);
        disclaimerText.setEditable(false);
        disclaimerText.setOpaque(false);
        disclaimerText.setForeground(Color.LIGHT_GRAY);
        disclaimerText.setFont(new Font("Dialog", Font.PLAIN, 10));
        
        panel.add(acknowledgeCheck);
        panel.add(Box.createVerticalStrut(10));
        panel.add(disclaimerText);
        
        // Store checkbox reference for button enable/disable
        acknowledgeCheck.addActionListener(e -> {
            acknowledged = acknowledgeCheck.isSelected();
            updateButtonStates();
        });
        
        return panel;
    }
    
    private JPanel createButtonPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        panel.setBackground(ColorScheme.PANEL_BACKGROUND);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));
        
        JButton cancelButton = new JButton("Cancel Trade");
        cancelButton.setFont(new Font("Dialog", Font.BOLD, 12));
        cancelButton.setPreferredSize(new Dimension(150, 35));
        cancelButton.addActionListener(e -> {
            acknowledged = false;
            dispose();
        });
        
        JButton proceedButton = new JButton("Proceed with Trade");
        proceedButton.setFont(new Font("Dialog", Font.BOLD, 12));
        proceedButton.setPreferredSize(new Dimension(150, 35));
        proceedButton.setBackground(Color.ORANGE);
        proceedButton.setForeground(Color.BLACK);
        proceedButton.setEnabled(false); // Disabled until checkbox checked
        proceedButton.addActionListener(e -> {
            if (acknowledged) {
                log.info("User acknowledged risks and proceeded with trade: {}", 
                        recommendation.getItemName());
                dispose();
            }
        });
        
        // Store button reference for enable/disable
        this.proceedButton = proceedButton;
        
        panel.add(cancelButton);
        panel.add(proceedButton);
        
        return panel;
    }
    
    private JButton proceedButton;
    
    private void updateButtonStates() {
        if (proceedButton != null) {
            proceedButton.setEnabled(acknowledged);
        }
    }
    
    private Color getRiskColor(RiskLevel riskLevel) {
        switch (riskLevel) {
            case HIGH:
                return Color.RED;
            case MEDIUM:
                return Color.ORANGE;
            case LOW:
            default:
                return Color.GREEN;
        }
    }
    
    /**
     * Show the dialog and return whether user acknowledged risks
     */
    public boolean showDialog() {
        setVisible(true);
        return acknowledged;
    }
    
    /**
     * Check if user acknowledged the risks
     */
    public boolean isAcknowledged() {
        return acknowledged;
    }
}

package com.example.ui.components;

import com.example.model.Alert;
import com.example.service.AlertManager;
import com.example.util.ColorScheme;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Section displaying recent alerts and notifications
 */
@Slf4j
public class AlertsSection extends JPanel {
    
    private final AlertManager alertManager;
    private final JPanel alertsContainer;
    private final JLabel titleLabel;
    
    private static final int MAX_ALERTS_DISPLAYED = 10;
    
    public AlertsSection(AlertManager alertManager) {
        this.alertManager = alertManager;
        
        setLayout(new BorderLayout());
        setBackground(ColorScheme.PANEL_BACKGROUND);
        setBorder(new EmptyBorder(0, 0, 5, 0));
        
        // Title with clear all button
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(ColorScheme.PANEL_BACKGROUND);
        headerPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        titleLabel = new JLabel("Alerts & Notifications");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 12));
        titleLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        headerPanel.add(titleLabel, BorderLayout.WEST);
        
        JButton clearButton = new JButton("Clear");
        clearButton.setFont(new Font("Arial", Font.PLAIN, 10));
        clearButton.setFocusPainted(false);
        clearButton.setBackground(ColorScheme.PANEL_BACKGROUND);
        clearButton.setForeground(ColorScheme.TEXT_SECONDARY);
        clearButton.setBorder(new EmptyBorder(2, 6, 2, 6));
        clearButton.addActionListener(e -> clearAllAlerts());
        headerPanel.add(clearButton, BorderLayout.EAST);
        
        add(headerPanel, BorderLayout.NORTH);
        
        // Alerts container with scroll
        alertsContainer = new JPanel();
        alertsContainer.setLayout(new BoxLayout(alertsContainer, BoxLayout.Y_AXIS));
        alertsContainer.setBackground(ColorScheme.PANEL_BACKGROUND);
        
        JScrollPane scrollPane = new JScrollPane(alertsContainer);
        scrollPane.setBorder(new EmptyBorder(0, 5, 5, 5));
        scrollPane.setBackground(ColorScheme.PANEL_BACKGROUND);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setPreferredSize(new Dimension(0, 150));
        
        add(scrollPane, BorderLayout.CENTER);
        
        // Initial load
        refresh();
    }
    
    /**
     * Refresh alerts display
     */
    public void refresh() {
        try {
            List<Alert> recentAlerts = alertManager.getRecentAlerts(MAX_ALERTS_DISPLAYED);
            
            if (recentAlerts.isEmpty()) {
                showEmptyState();
                return;
            }
            
            // Clear old cards
            alertsContainer.removeAll();
            
            // Add alert cards
            for (Alert alert : recentAlerts) {
                AlertCard card = new AlertCard(alert, alertManager);
                alertsContainer.add(card);
                alertsContainer.add(Box.createVerticalStrut(3));
            }
            
            // Update title with count
            int unacknowledgedCount = (int) recentAlerts.stream()
                    .filter(a -> !a.isAcknowledged())
                    .count();
            
            if (unacknowledgedCount > 0) {
                titleLabel.setText(String.format("Alerts & Notifications (%d new)", unacknowledgedCount));
            } else {
                titleLabel.setText("Alerts & Notifications");
            }
            
            alertsContainer.revalidate();
            alertsContainer.repaint();
            
        } catch (Exception e) {
            log.error("Error refreshing alerts", e);
            showErrorState();
        }
    }
    
    /**
     * Add a new alert at the top
     */
    public void addAlert(Alert alert) {
        SwingUtilities.invokeLater(() -> {
            AlertCard card = new AlertCard(alert, alertManager);
            alertsContainer.add(card, 0);
            alertsContainer.add(Box.createVerticalStrut(3), 1);
            
            // Limit number of displayed alerts
            while (alertsContainer.getComponentCount() > (MAX_ALERTS_DISPLAYED * 2)) {
                alertsContainer.remove(alertsContainer.getComponentCount() - 1);
            }
            
            alertsContainer.revalidate();
            alertsContainer.repaint();
            
            // Update title
            refresh();
        });
    }
    
    /**
     * Clear all alerts
     */
    private void clearAllAlerts() {
        int result = JOptionPane.showConfirmDialog(
                this,
                "Clear all alerts?",
                "Confirm Clear",
                JOptionPane.YES_NO_OPTION);
        
        if (result == JOptionPane.YES_OPTION) {
            try {
                alertManager.clearAllAlerts();
                refresh();
            } catch (Exception e) {
                log.error("Error clearing alerts", e);
                JOptionPane.showMessageDialog(this, 
                        "Failed to clear alerts: " + e.getMessage(),
                        "Error", 
                        JOptionPane.ERROR_MESSAGE);
            }
        }
    }
    
    private void showEmptyState() {
        alertsContainer.removeAll();
        
        JLabel emptyLabel = new JLabel("<html><center>"
                + "No alerts yet<br>"
                + "<span style='font-size:10px; color:rgb(128,128,128);'>You'll be notified of important events here</span>"
                + "</center></html>");
        emptyLabel.setForeground(ColorScheme.TEXT_MUTED);
        emptyLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        emptyLabel.setHorizontalAlignment(SwingConstants.CENTER);
        emptyLabel.setBorder(new EmptyBorder(20, 10, 20, 10));
        
        alertsContainer.add(emptyLabel);
        titleLabel.setText("Alerts & Notifications");
        alertsContainer.revalidate();
        alertsContainer.repaint();
    }
    
    private void showErrorState() {
        alertsContainer.removeAll();
        
        JLabel errorLabel = new JLabel("<html><center>"
                + "Error loading alerts<br>"
                + "<span style='font-size:10px;'>Check logs for details</span>"
                + "</center></html>");
        errorLabel.setForeground(ColorScheme.CRITICAL);
        errorLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        errorLabel.setHorizontalAlignment(SwingConstants.CENTER);
        errorLabel.setBorder(new EmptyBorder(20, 0, 20, 0));
        
        alertsContainer.add(errorLabel);
        alertsContainer.revalidate();
        alertsContainer.repaint();
    }
}

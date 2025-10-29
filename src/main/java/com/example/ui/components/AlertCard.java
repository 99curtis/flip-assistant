package com.example.ui.components;

import com.example.model.Alert;
import com.example.service.AlertManager;
import com.example.util.ColorScheme;
import com.example.util.TimeFormatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Card component displaying an individual alert
 */
public class AlertCard extends JPanel {
    
    private final Alert alert;
    private final AlertManager alertManager;
    
    public AlertCard(Alert alert, AlertManager alertManager) {
        this.alert = alert;
        this.alertManager = alertManager;
        
        init();
    }
    
    private void init() {
        setLayout(new BorderLayout(5, 3));
        setBackground(ColorScheme.CARD_BACKGROUND);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.getAlertColor(alert.getUrgency()), 2),
                new EmptyBorder(5, 8, 5, 8)
        ));
        
        // Left side - urgency indicator and content
        JPanel leftPanel = new JPanel(new BorderLayout(5, 2));
        leftPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        // Urgency badge
        JLabel urgencyLabel = new JLabel(getUrgencyText(alert.getUrgency()));
        urgencyLabel.setFont(new Font("Arial", Font.BOLD, 10));
        urgencyLabel.setForeground(Color.WHITE);
        urgencyLabel.setOpaque(true);
        urgencyLabel.setBackground(ColorScheme.getAlertColor(alert.getUrgency()));
        urgencyLabel.setBorder(new EmptyBorder(2, 4, 2, 4));
        leftPanel.add(urgencyLabel, BorderLayout.WEST);
        
        // Content panel
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(ColorScheme.CARD_BACKGROUND);
        
        // Title
        JLabel titleLabel = new JLabel(alert.getTitle());
        titleLabel.setFont(new Font("Arial", Font.BOLD, 11));
        titleLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        contentPanel.add(titleLabel);
        
        // Message (truncated if too long)
        String message = alert.getMessage();
        if (message.length() > 100) {
            message = message.substring(0, 97) + "...";
        }
        JLabel messageLabel = new JLabel("<html>" + message.replace("\n", "<br>") + "</html>");
        messageLabel.setFont(new Font("Arial", Font.PLAIN, 10));
        messageLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        contentPanel.add(messageLabel);
        
        // Timestamp
        JLabel timeLabel = new JLabel(TimeFormatter.formatTimeAgo(alert.getCreatedAt()));
        timeLabel.setFont(new Font("Arial", Font.ITALIC, 9));
        timeLabel.setForeground(ColorScheme.TEXT_MUTED);
        contentPanel.add(timeLabel);
        
        leftPanel.add(contentPanel, BorderLayout.CENTER);
        add(leftPanel, BorderLayout.CENTER);
        
        // Right side - action buttons
        if (!alert.isAcknowledged()) {
            JPanel rightPanel = new JPanel();
            rightPanel.setLayout(new BoxLayout(rightPanel, BoxLayout.Y_AXIS));
            rightPanel.setBackground(ColorScheme.CARD_BACKGROUND);
            
            // Acknowledge button
            JButton ackButton = new JButton("OK");
            ackButton.setFont(new Font("Arial", Font.BOLD, 10));
            ackButton.setFocusPainted(false);
            ackButton.setBackground(ColorScheme.BUTTON_SUCCESS);
            ackButton.setForeground(Color.WHITE);
            ackButton.setBorder(new EmptyBorder(3, 8, 3, 8));
            ackButton.setToolTipText("Acknowledge");
            ackButton.addActionListener(e -> acknowledgeAlert());
            rightPanel.add(ackButton);
            
            // Act Now button (if urgent)
            if (alert.getUrgency() == com.example.model.enums.AlertUrgency.CRITICAL ||
                    alert.getUrgency() == com.example.model.enums.AlertUrgency.HIGH) {
                rightPanel.add(Box.createVerticalStrut(3));
                
                JButton actButton = new JButton("ACT");
                actButton.setFont(new Font("Arial", Font.BOLD, 9));
                actButton.setFocusPainted(false);
                actButton.setBackground(ColorScheme.BUTTON_DANGER);
                actButton.setForeground(Color.WHITE);
                actButton.setBorder(new EmptyBorder(2, 6, 2, 6));
                actButton.setToolTipText("Take action");
                actButton.addActionListener(e -> handleAction());
                rightPanel.add(actButton);
            }
            
            add(rightPanel, BorderLayout.EAST);
        } else {
            // Show acknowledged indicator
            JLabel ackLabel = new JLabel("ACK");
            ackLabel.setFont(new Font("Arial", Font.BOLD, 10));
            ackLabel.setForeground(ColorScheme.TEXT_MUTED);
            ackLabel.setToolTipText("Acknowledged");
            add(ackLabel, BorderLayout.EAST);
        }
        
        // Add hover effect
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                if (!alert.isAcknowledged()) {
                    setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
                    leftPanel.setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
                    contentPanel.setBackground(ColorScheme.CARD_BACKGROUND_HOVER);
                }
            }
            
            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                setBackground(ColorScheme.CARD_BACKGROUND);
                leftPanel.setBackground(ColorScheme.CARD_BACKGROUND);
                contentPanel.setBackground(ColorScheme.CARD_BACKGROUND);
            }
        });
    }
    
    private String getUrgencyText(com.example.model.enums.AlertUrgency urgency) {
        switch (urgency) {
            case CRITICAL:
                return "CRIT";
            case HIGH:
                return "HIGH";
            case MEDIUM:
                return "MED";
            case LOW:
                return "LOW";
            default:
                return "INFO";
        }
    }
    
    private void acknowledgeAlert() {
        try {
            alertManager.acknowledgeAlert(alert.getId());
            
            // Update UI to show acknowledged state
            SwingUtilities.invokeLater(() -> {
                removeAll();
                init();
                revalidate();
                repaint();
            });
            
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, 
                    "Failed to acknowledge alert: " + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void handleAction() {
        // Show recommended actions with detailed instructions
        if (alert.getRecommendedActions() != null && !alert.getRecommendedActions().isEmpty()) {
            StringBuilder actions = new StringBuilder("<html><b>Recommended Actions:</b><br><br>");
            for (int i = 0; i < alert.getRecommendedActions().size(); i++) {
                actions.append((i + 1)).append(". ")
                        .append(alert.getRecommendedActions().get(i))
                        .append("<br>");
            }
            
            // Add contextual information based on alert
            actions.append("<br><b>Item:</b> ").append(alert.getItemName()).append("<br>");
            actions.append("<b>Type:</b> ").append(alert.getType()).append("<br>");
            actions.append("<b>Urgency:</b> ").append(alert.getUrgency()).append("<br>");
            
            actions.append("</html>");
            
            JOptionPane.showMessageDialog(this,
                    actions.toString(),
                    "Action Required - " + alert.getItemName(),
                    JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this,
                    String.format("<html><b>%s</b><br><br>%s<br><br>Please review and take appropriate action.</html>",
                            alert.getItemName(), alert.getMessage()),
                    "Action Required",
                    JOptionPane.INFORMATION_MESSAGE);
        }
        
        acknowledgeAlert();
    }
}

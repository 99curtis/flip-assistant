package com.example.ui.components;

import com.example.model.Alert;
import com.example.util.ColorScheme;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Critical alert notification displayed as a prominent modal dialog
 */
@Slf4j
public class CriticalAlertNotification extends JDialog {
    
    private final Alert alert;
    private final Runnable onActionTaken;
    private boolean dismissed = false;
    private Timer flashTimer;
    
    public CriticalAlertNotification(Frame parent, Alert alert, Runnable onActionTaken) {
        super(parent, "CRITICAL ALERT", true);
        this.alert = alert;
        this.onActionTaken = onActionTaken;
        
        init();
    }
    
    private void init() {
        setLayout(new BorderLayout(15, 15));
        getContentPane().setBackground(ColorScheme.CRITICAL_ALERT);
        setUndecorated(false);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        
        // Prevent closing without action
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmDismiss();
            }
        });
        
        // Main content panel with white background
        JPanel contentPanel = new JPanel(new BorderLayout(10, 10));
        contentPanel.setBackground(Color.WHITE);
        contentPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.CRITICAL_ALERT, 5),
                new EmptyBorder(20, 20, 20, 20)
        ));
        
        // Top - Warning icon and title
        JPanel headerPanel = createHeaderPanel();
        contentPanel.add(headerPanel, BorderLayout.NORTH);
        
        // Center - Alert content
        JPanel messagePanel = createMessagePanel();
        contentPanel.add(messagePanel, BorderLayout.CENTER);
        
        // Bottom - Action buttons
        JPanel buttonPanel = createButtonPanel();
        contentPanel.add(buttonPanel, BorderLayout.SOUTH);
        
        add(contentPanel, BorderLayout.CENTER);
        
        // Start flashing border
        startFlashing();
        
        // Dialog settings
        setSize(500, 350);
        setLocationRelativeTo(getParent());
        setAlwaysOnTop(true);
    }
    
    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout(15, 0));
        panel.setBackground(Color.WHITE);
        
        // Warning icon placeholder
        JLabel iconLabel = new JLabel("!");
        iconLabel.setFont(new Font("Arial", Font.BOLD, 48));
        iconLabel.setForeground(Color.WHITE);
        iconLabel.setBackground(ColorScheme.CRITICAL_ALERT);
        iconLabel.setOpaque(true);
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        iconLabel.setPreferredSize(new Dimension(60, 60));
        iconLabel.setBorder(BorderFactory.createLineBorder(ColorScheme.CRITICAL_ALERT, 2));
        panel.add(iconLabel, BorderLayout.WEST);
        
        // Title and subtitle
        JPanel textPanel = new JPanel();
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.setBackground(Color.WHITE);
        
        JLabel titleLabel = new JLabel("CRITICAL ALERT");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 24));
        titleLabel.setForeground(ColorScheme.CRITICAL_ALERT);
        textPanel.add(titleLabel);
        
        JLabel subtitleLabel = new JLabel("Immediate Action Required");
        subtitleLabel.setFont(new Font("Arial", Font.PLAIN, 14));
        subtitleLabel.setForeground(ColorScheme.TEXT_SECONDARY);
        textPanel.add(subtitleLabel);
        
        panel.add(textPanel, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createMessagePanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(15, 0, 15, 0));
        
        // Alert type label
        JLabel typeLabel = new JLabel(alert.getType().toString() + " Alert");
        typeLabel.setFont(new Font("Arial", Font.BOLD, 16));
        typeLabel.setForeground(Color.BLACK);
        typeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(typeLabel);
        
        panel.add(Box.createVerticalStrut(10));
        
        // Main message
        JTextArea messageArea = new JTextArea(alert.getMessage());
        messageArea.setEditable(false);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setBackground(Color.WHITE);
        messageArea.setForeground(Color.BLACK);
        messageArea.setFont(new Font("Arial", Font.PLAIN, 14));
        messageArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.BORDER_DEFAULT),
                new EmptyBorder(10, 10, 10, 10)
        ));
        messageArea.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(messageArea);
        
        panel.add(Box.createVerticalStrut(15));
        
        // Situation explanation
        JLabel situationLabel = new JLabel("Current Situation:");
        situationLabel.setFont(new Font("Arial", Font.BOLD, 12));
        situationLabel.setForeground(Color.BLACK);
        situationLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(situationLabel);
        
        panel.add(Box.createVerticalStrut(5));
        
        String situationText = generateSituationText();
        JTextArea situationArea = new JTextArea(situationText);
        situationArea.setEditable(false);
        situationArea.setLineWrap(true);
        situationArea.setWrapStyleWord(true);
        situationArea.setBackground(new Color(250, 250, 250));
        situationArea.setForeground(Color.BLACK);
        situationArea.setFont(new Font("Arial", Font.PLAIN, 12));
        situationArea.setBorder(new EmptyBorder(8, 8, 8, 8));
        situationArea.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(situationArea);
        
        return panel;
    }
    
    private JPanel createButtonPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        panel.setBackground(Color.WHITE);
        
        // Primary action button
        JButton actionButton = new JButton(getPrimaryActionText());
        actionButton.setFont(new Font("Arial", Font.BOLD, 14));
        actionButton.setFocusPainted(false);
        actionButton.setBackground(ColorScheme.CRITICAL_ALERT);
        actionButton.setForeground(Color.WHITE);
        actionButton.setBorder(new EmptyBorder(12, 30, 12, 30));
        actionButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        actionButton.addActionListener(e -> handlePrimaryAction());
        panel.add(actionButton);
        
        // Dismiss button
        JButton dismissButton = new JButton("Dismiss (I'll handle this)");
        dismissButton.setFont(new Font("Arial", Font.PLAIN, 12));
        dismissButton.setFocusPainted(false);
        dismissButton.setBackground(Color.WHITE);
        dismissButton.setForeground(ColorScheme.TEXT_SECONDARY);
        dismissButton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColorScheme.BORDER_DEFAULT),
                new EmptyBorder(10, 20, 10, 20)
        ));
        dismissButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        dismissButton.addActionListener(e -> confirmDismiss());
        panel.add(dismissButton);
        
        return panel;
    }
    
    private String getPrimaryActionText() {
        switch (alert.getType()) {
            case STOP_LOSS:
            case PRICE_BELOW:
                return "EXIT POSITION NOW";
            case TAKE_PROFIT:
            case PRICE_ABOVE:
                return "TAKE PROFIT NOW";
            case BUY_SIGNAL:
                return "VIEW BUY OPPORTUNITY";
            case SELL_SIGNAL:
                return "VIEW SELL OPPORTUNITY";
            default:
                return "VIEW DETAILS";
        }
    }
    
    private String generateSituationText() {
        switch (alert.getType()) {
            case STOP_LOSS:
                return "Your position has reached the stop-loss threshold. Further losses may occur if you don't exit immediately.";
            case TAKE_PROFIT:
                return "Your position has reached the profit target. Market conditions may change - consider taking profit now.";
            case PRICE_BELOW:
                return "Price has dropped significantly. Review the situation and consider exiting to prevent further losses.";
            case BUY_SIGNAL:
            case SELL_SIGNAL:
                return "A trading opportunity has reached optimal entry conditions. Act quickly before market conditions change.";
            case MARKET_REVERSAL:
                return "Market trend has reversed. Review your positions and adjust your strategy accordingly.";
            default:
                return "This alert requires your immediate attention.";
        }
    }
    
    private void handlePrimaryAction() {
        stopFlashing();
        dismissed = true;
        
        if (onActionTaken != null) {
            onActionTaken.run();
        }
        
        JOptionPane.showMessageDialog(this,
                "Alert acknowledged.\n\n" +
                "The plugin will automatically track any trades you make at the Grand Exchange.",
                "Alert Acknowledged",
                JOptionPane.INFORMATION_MESSAGE);
        
        dispose();
    }
    
    private void confirmDismiss() {
        int result = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to dismiss this critical alert?\n\n" +
                "You are responsible for monitoring this situation manually.",
                "Confirm Dismiss",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        
        if (result == JOptionPane.YES_OPTION) {
            stopFlashing();
            dismissed = true;
            dispose();
        }
    }
    
    private void startFlashing() {
        flashTimer = new Timer(500, e -> {
            Container contentPane = getContentPane();
            Component comp = contentPane.getComponent(0);
            if (comp instanceof JPanel) {
                JPanel panel = (JPanel) comp;
                Color currentBorder = ((javax.swing.border.LineBorder) 
                        ((javax.swing.border.CompoundBorder) panel.getBorder()).getOutsideBorder()).getLineColor();
                
                if (currentBorder.equals(ColorScheme.CRITICAL_ALERT)) {
                    panel.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(255, 200, 200), 5),
                            new EmptyBorder(20, 20, 20, 20)
                    ));
                } else {
                    panel.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(ColorScheme.CRITICAL_ALERT, 5),
                            new EmptyBorder(20, 20, 20, 20)
                    ));
                }
            }
        });
        flashTimer.start();
    }
    
    private void stopFlashing() {
        if (flashTimer != null) {
            flashTimer.stop();
            flashTimer = null;
        }
    }
    
    /**
     * Show the notification dialog
     */
    public void showNotification() {
        setVisible(true);
    }
    
    /**
     * Check if the alert was dismissed
     */
    public boolean wasDismissed() {
        return dismissed;
    }
}

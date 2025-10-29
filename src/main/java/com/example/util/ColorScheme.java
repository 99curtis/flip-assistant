package com.example.util;

import java.awt.Color;

/**
 * Defines color scheme for the GE Trading Assistant UI
 */
public class ColorScheme {
    
    // Signal Colors
    public static final Color BUY_SIGNAL = new Color(34, 139, 34);      // Forest Green
    public static final Color SELL_SIGNAL = new Color(220, 20, 60);     // Crimson
    public static final Color EXIT_SIGNAL = new Color(255, 140, 0);     // Dark Orange
    public static final Color HOLD_SIGNAL = new Color(70, 130, 180);    // Steel Blue
    
    // Health Status Colors
    public static final Color HEALTHY = new Color(46, 204, 113);        // Emerald
    public static final Color MONITOR = new Color(241, 196, 15);        // Yellow/Warning
    public static final Color CRITICAL = new Color(231, 76, 60);        // Red/Danger
    
    // Risk Level Colors
    public static final Color LOW_RISK = new Color(46, 204, 113);       // Green
    public static final Color MEDIUM_RISK = new Color(243, 156, 18);    // Orange
    public static final Color HIGH_RISK = new Color(231, 76, 60);       // Red
    
    // Profit/Loss Colors
    public static final Color PROFIT = new Color(39, 174, 96);          // Green
    public static final Color LOSS = new Color(192, 57, 43);            // Red
    public static final Color NEUTRAL = new Color(149, 165, 166);       // Gray
    
    // Alert Urgency Colors
    public static final Color CRITICAL_ALERT = new Color(192, 57, 43);   // Red
    public static final Color HIGH_ALERT = new Color(230, 126, 34);      // Orange
    public static final Color MEDIUM_ALERT = new Color(241, 196, 15);    // Yellow
    public static final Color LOW_ALERT = new Color(52, 152, 219);       // Blue
    
    // Background Colors (RuneLite compatible)
    public static final Color PANEL_BACKGROUND = new Color(30, 30, 30);
    public static final Color CARD_BACKGROUND = new Color(40, 40, 40);
    public static final Color CARD_BACKGROUND_HOVER = new Color(50, 50, 50);
    
    // Accent Color
    public static final Color ACCENT = new Color(52, 152, 219);         // Bright Blue
    
    // Text Colors
    public static final Color TEXT_PRIMARY = Color.WHITE;
    public static final Color TEXT_SECONDARY = new Color(176, 176, 176);
    public static final Color TEXT_MUTED = new Color(128, 128, 128);
    
    // Border Colors
    public static final Color BORDER_DEFAULT = new Color(60, 60, 60);
    public static final Color BORDER_HIGHLIGHT = new Color(100, 100, 100);
    
    // Scrollbar Colors
    public static final Color SCROLLBAR_TRACK = new Color(25, 25, 25);      // Very dark grey
    public static final Color SCROLLBAR_THUMB = new Color(70, 70, 70);      // Dark grey
    
    // Button Colors
    public static final Color BUTTON_PRIMARY = new Color(41, 128, 185);
    public static final Color BUTTON_PRIMARY_HOVER = new Color(52, 152, 219);
    public static final Color BUTTON_SUCCESS = new Color(39, 174, 96);
    public static final Color BUTTON_SUCCESS_HOVER = new Color(46, 204, 113);
    public static final Color BUTTON_DANGER = new Color(192, 57, 43);
    public static final Color BUTTON_DANGER_HOVER = new Color(231, 76, 60);
    
    // Confidence Score Colors (gradient)
    public static Color getConfidenceColor(double confidence) {
        if (confidence >= 80) {
            return new Color(46, 204, 113); // High confidence - Green
        } else if (confidence >= 60) {
            return new Color(241, 196, 15); // Medium confidence - Yellow
        } else if (confidence >= 40) {
            return new Color(243, 156, 18); // Low confidence - Orange
        } else {
            return new Color(231, 76, 60); // Very low confidence - Red
        }
    }
    
    /**
     * Get color for profit/loss percentage
     */
    public static Color getProfitLossColor(double percentage) {
        if (percentage > 0) {
            return PROFIT;
        } else if (percentage < 0) {
            return LOSS;
        } else {
            return NEUTRAL;
        }
    }
    
    /**
     * Get health status color
     */
    public static Color getHealthColor(com.example.model.enums.PositionHealth health) {
        switch (health) {
            case HEALTHY:
                return HEALTHY;
            case MONITOR:
                return MONITOR;
            case CRITICAL:
                return CRITICAL;
            default:
                return NEUTRAL;
        }
    }
    
    /**
     * Get risk level color
     */
    public static Color getRiskColor(com.example.model.enums.RiskLevel risk) {
        switch (risk) {
            case LOW:
                return LOW_RISK;
            case MEDIUM:
                return MEDIUM_RISK;
            case HIGH:
                return HIGH_RISK;
            default:
                return NEUTRAL;
        }
    }
    
    /**
     * Get signal type color
     */
    public static Color getSignalColor(com.example.model.enums.SignalType signal) {
        switch (signal) {
            case BUY:
                return BUY_SIGNAL;
            case SELL:
                return SELL_SIGNAL;
            case EXIT:
                return EXIT_SIGNAL;
            case HOLD:
                return HOLD_SIGNAL;
            default:
                return NEUTRAL;
        }
    }
    
    /**
     * Get alert urgency color
     */
    public static Color getAlertColor(com.example.model.enums.AlertUrgency urgency) {
        switch (urgency) {
            case CRITICAL:
                return CRITICAL_ALERT;
            case HIGH:
                return HIGH_ALERT;
            case MEDIUM:
                return MEDIUM_ALERT;
            case LOW:
                return LOW_ALERT;
            default:
                return NEUTRAL;
        }
    }
}

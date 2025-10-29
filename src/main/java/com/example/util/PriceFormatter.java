package com.example.util;

import java.text.DecimalFormat;

/**
 * Utility class for formatting prices and numbers
 */
public class PriceFormatter {
    
    private static final DecimalFormat GP_FORMAT = new DecimalFormat("#,###");
    private static final DecimalFormat PERCENTAGE_FORMAT = new DecimalFormat("0.0");
    private static final DecimalFormat PERCENTAGE_FORMAT_PRECISE = new DecimalFormat("0.00");
    
    /**
     * Format GP amount with K/M/B suffix
     * Examples: 1,234 -> "1.2K", 1,234,567 -> "1.2M"
     */
    public static String formatGP(long amount) {
        if (amount >= 1_000_000_000) {
            return String.format("%.1fB", amount / 1_000_000_000.0);
        } else if (amount >= 1_000_000) {
            return String.format("%.1fM", amount / 1_000_000.0);
        } else if (amount >= 10_000) {
            return String.format("%.1fK", amount / 1_000.0);
        } else {
            return GP_FORMAT.format(amount);
        }
    }
    
    /**
     * Format GP amount with full number and "gp" suffix
     * Example: 1234567 -> "1,234,567 gp"
     */
    public static String formatGPFull(long amount) {
        return GP_FORMAT.format(amount) + " gp";
    }
    
    /**
     * Format percentage with sign
     * Examples: 15.234 -> "+15.2%", -5.678 -> "-5.7%"
     */
    public static String formatPercentage(double percentage) {
        String sign = percentage >= 0 ? "+" : "";
        return sign + PERCENTAGE_FORMAT.format(percentage) + "%";
    }
    
    /**
     * Format percentage with precise decimals
     * Examples: 15.234 -> "+15.23%"
     */
    public static String formatPercentagePrecise(double percentage) {
        String sign = percentage >= 0 ? "+" : "";
        return sign + PERCENTAGE_FORMAT_PRECISE.format(percentage) + "%";
    }
    
    /**
     * Format confidence score
     * Example: 84.5 -> "85% Confident"
     */
    public static String formatConfidence(double confidence) {
        return Math.round(confidence) + "% Confident";
    }
    
    /**
     * Format profit/loss with color indicator
     * Example: 15000, 10.5 -> "+15.0K (+10.5%)"
     */
    public static String formatProfitLoss(long profitGP, double profitPercent) {
        String sign = profitGP >= 0 ? "+" : "";
        return sign + formatGP(profitGP) + " (" + formatPercentage(profitPercent) + ")";
    }
    
    /**
     * Format quantity with item name
     * Example: 150, "Dragon bones" -> "150x Dragon bones"
     */
    public static String formatQuantity(int quantity, String itemName) {
        return quantity + "x " + itemName;
    }
    
    /**
     * Format capital requirement
     * Example: 435600 -> "Capital: 436K"
     */
    public static String formatCapital(long capital) {
        return "Capital: " + formatGP(capital);
    }
    
    /**
     * Format time duration in human-readable format
     * Examples: 3661 seconds -> "1h 1m", 45 seconds -> "45s"
     */
    public static String formatDuration(long seconds) {
        if (seconds < 60) {
            return seconds + "s";
        } else if (seconds < 3600) {
            long minutes = seconds / 60;
            long secs = seconds % 60;
            return secs > 0 ? minutes + "m " + secs + "s" : minutes + "m";
        } else if (seconds < 86400) {
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            return minutes > 0 ? hours + "h " + minutes + "m" : hours + "h";
        } else {
            long days = seconds / 86400;
            long hours = (seconds % 86400) / 3600;
            return hours > 0 ? days + "d " + hours + "h" : days + "d";
        }
    }
    
    /**
     * Format time remaining with urgency indicator
     * Example: 1800 seconds -> "⏰ 30m left"
     */
    public static String formatTimeRemaining(long seconds) {
        return "⏰ " + formatDuration(seconds) + " left";
    }
    
    /**
     * Format price for display
     * Example: 2450 -> "2,450 gp"
     */
    public static String formatPrice(long price) {
        return GP_FORMAT.format(price) + " gp";
    }
}

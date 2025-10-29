package com.example.util;

import java.time.Duration;
import java.time.Instant;

/**
 * Utility class for formatting time-related information
 */
public class TimeFormatter {
    
    /**
     * Format time ago from instant
     * Examples: "5 seconds ago", "2 minutes ago", "3 hours ago"
     */
    public static String formatTimeAgo(Instant instant) {
        if (instant == null) {
            return "Unknown";
        }
        
        Duration duration = Duration.between(instant, Instant.now());
        long seconds = duration.getSeconds();
        
        if (seconds < 60) {
            return seconds + " second" + (seconds != 1 ? "s" : "") + " ago";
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
    
    /**
     * Format time until a future instant
     * Examples: "Valid for: 45 minutes", "Valid for: 2 hours"
     */
    public static String formatTimeUntil(Instant future) {
        if (future == null) {
            return "No time limit";
        }
        
        Duration duration = Duration.between(Instant.now(), future);
        long seconds = duration.getSeconds();
        
        if (seconds <= 0) {
            return "Expired";
        }
        
        return "Valid for: " + PriceFormatter.formatDuration(seconds);
    }
    
    /**
     * Get countdown text with urgency
     * Examples: "⏰ URGENT: 5m left", "15m remaining"
     */
    public static String formatCountdown(Instant validUntil) {
        if (validUntil == null) {
            return "";
        }
        
        Duration duration = Duration.between(Instant.now(), validUntil);
        long seconds = duration.getSeconds();
        
        if (seconds <= 0) {
            return "EXPIRED";
        } else if (seconds < 900) { // Less than 15 minutes
            return "⏰ URGENT: " + PriceFormatter.formatDuration(seconds) + " left";
        } else {
            return PriceFormatter.formatDuration(seconds) + " remaining";
        }
    }
    
    /**
     * Check if time window is urgent (less than 15 minutes)
     */
    public static boolean isUrgent(Instant validUntil) {
        if (validUntil == null) {
            return false;
        }
        
        Duration duration = Duration.between(Instant.now(), validUntil);
        return duration.getSeconds() < 900 && duration.getSeconds() > 0;
    }
    
    /**
     * Check if time window has expired
     */
    public static boolean isExpired(Instant validUntil) {
        if (validUntil == null) {
            return false;
        }
        
        return Instant.now().isAfter(validUntil);
    }
    
    /**
     * Format hold duration
     * Example: "Held for: 2h 15m"
     */
    public static String formatHoldDuration(Instant entryTime) {
        if (entryTime == null) {
            return "Unknown";
        }
        
        Duration duration = Duration.between(entryTime, Instant.now());
        return "Held for: " + PriceFormatter.formatDuration(duration.getSeconds());
    }
}

package com.example.model;

import com.example.model.enums.AlertType;
import com.example.model.enums.AlertUrgency;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * Alert notification for user
 */
@Data
@Builder
public class Alert {
    private final String id;                    // Unique alert ID
    private final AlertType type;
    private final AlertUrgency urgency;
    private final String title;
    private final String message;
    private final int itemId;
    private final String itemName;
    private final List<String> recommendedActions;
    private final Instant createdAt;
    private boolean acknowledged;
    private Instant acknowledgedAt;
    private final boolean playSound;
    private final String soundFile;
    private final boolean autoExecute;
    private final int positionId;               // Reference to position if applicable
    
    /**
     * Check if alert is expired (older than 1 hour)
     */
    public boolean isExpired() {
        return Instant.now().getEpochSecond() - createdAt.getEpochSecond() > 3600;
    }
    
    /**
     * Generate unique ID for alert
     */
    public static String generateId() {
        return "ALERT_" + System.currentTimeMillis() + "_" + 
               (int)(Math.random() * 10000);
    }
}

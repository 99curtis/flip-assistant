package com.example.model.enums;

/**
 * Urgency level of an alert
 */
public enum AlertUrgency {
    CRITICAL,   // Immediate action required (stop-loss, urgent exit)
    HIGH,       // Action needed soon (take-profit, market reversal)
    MEDIUM,     // Should review (new opportunity)
    LOW         // Informational (watchlist update)
}

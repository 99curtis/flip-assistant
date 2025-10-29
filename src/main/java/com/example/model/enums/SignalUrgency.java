package com.example.model.enums;

/**
 * Urgency level of a trading signal
 */
public enum SignalUrgency {
    IMMEDIATE,   // Act within 15 minutes
    HIGH,        // Act within 1 hour
    MEDIUM,      // Act within 6 hours
    LOW          // Act within 24 hours
}

package com.example.model.enums;

/**
 * Health status of a trading position
 */
public enum PositionHealth {
    HEALTHY,    // On track, no concerns
    MONITOR,    // Some concerns, watch closely
    CRITICAL    // Immediate action may be needed
}

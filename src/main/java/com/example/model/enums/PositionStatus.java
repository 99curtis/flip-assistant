package com.example.model.enums;

/**
 * Status of a trading position
 */
public enum PositionStatus {
    ACTIVE,    // Position is open and being monitored
    EXITING,   // Position is being closed
    CLOSED     // Position has been closed
}

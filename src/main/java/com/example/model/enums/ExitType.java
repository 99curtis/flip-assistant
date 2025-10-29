package com.example.model.enums;

/**
 * Type of exit strategy
 */
public enum ExitType {
    STOP_LOSS,         // Exit due to stop-loss trigger
    TAKE_PROFIT,       // Exit due to take-profit target
    TIME_BASED,        // Exit due to time limit
    MARKET_REVERSAL,   // Exit due to market reversal detection
    MANUAL             // Manual exit by user
}

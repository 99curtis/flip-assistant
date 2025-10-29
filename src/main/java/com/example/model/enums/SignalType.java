package com.example.model.enums;

/**
 * Type of trading signal
 */
public enum SignalType {
    BUY,      // Signal to enter a position (buy to flip)
    SELL,     // Signal to exit a position at profit
    HOLD,     // Hold current position
    EXIT      // Exit position regardless of profit/loss
}

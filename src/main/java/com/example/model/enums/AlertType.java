package com.example.model.enums;

/**
 * Type of alert notification
 */
public enum AlertType {
    PRICE_ABOVE,       // Price exceeded threshold
    PRICE_BELOW,       // Price dropped below threshold
    MARGIN_ABOVE,      // Margin exceeded threshold
    VOLUME_SPIKE,      // Volume spike detected
    MARKET_REVERSAL,   // Market reversal detected
    STOP_LOSS,         // Stop-loss triggered
    TAKE_PROFIT,       // Take-profit target reached
    BUY_SIGNAL,        // Buy signal generated
    SELL_SIGNAL,       // Sell signal generated
    EXIT_SIGNAL        // Exit signal generated
}

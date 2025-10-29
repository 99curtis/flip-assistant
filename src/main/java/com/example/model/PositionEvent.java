package com.example.model;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

/**
 * An event that occurred during a position's lifecycle
 */
@Data
@Builder
public class PositionEvent {
    private final String eventType;      // OPENED/STOP_LOSS/TAKE_PROFIT/EXIT_SIGNAL/CLOSED
    private final Instant eventTime;
    private final long price;
    private final double profitGP;
    private final double profitPercent;
    private final String message;
}

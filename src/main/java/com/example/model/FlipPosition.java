package com.example.model;

import com.example.model.enums.PositionHealth;
import com.example.model.enums.PositionStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * An active trading position (flip) being monitored
 */
@Data
@Builder
public class FlipPosition {
    private final int itemId;
    private final String itemName;
    private final int quantity;
    private final long buyPrice;
    private final long targetSellPrice;
    private long currentMarketPrice;
    private PositionStatus buyStatus;
    private PositionStatus sellStatus;
    private final Instant positionOpenedAt;
    private Instant estimatedExitTime;
    private double currentProfitGP;
    private double currentProfitPercent;
    private long stopLossPrice;
    private long takeProfitPrice;
    private boolean stopLossTriggered;
    private boolean takeProfitTriggered;
    private ExitStrategy exitStrategy;
    private final String entryCondition;
    private String currentCondition;
    private final List<PositionEvent> events;
    private PositionHealth health;
}

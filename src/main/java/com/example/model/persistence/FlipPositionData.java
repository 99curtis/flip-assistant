package com.example.model.persistence;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Serializable version of FlipPosition for JSON persistence
 */
@Data
@Builder
public class FlipPositionData {
    private int itemId;
    private String itemName;
    private int quantity;
    private long buyPrice;
    private long targetSellPrice;
    private long currentMarketPrice;
    private String buyStatus; // PositionStatus as string
    private String sellStatus;
    private Instant positionOpenedAt;
    private Instant estimatedExitTime;
    private double currentProfitGP;
    private double currentProfitPercent;
    private long stopLossPrice;
    private long takeProfitPrice;
    private boolean stopLossTriggered;
    private boolean takeProfitTriggered;
    private String entryCondition;
    private String currentCondition;
    private String health; // PositionHealth as string
    
    @Builder.Default
    private List<PositionEventData> events = new ArrayList<>();
    
    /**
     * Event within a position's lifecycle
     */
    @Data
    @Builder
    public static class PositionEventData {
        private String eventType;
        private Instant eventTime;
        private long price;
        private double profitGP;
        private double profitPercent;
        private String message;
    }
}

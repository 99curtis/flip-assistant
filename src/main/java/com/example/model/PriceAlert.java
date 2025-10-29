package com.example.model;

import com.example.model.enums.AlertType;
import com.example.model.enums.AlertUrgency;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * A price or position alert notification
 */
@Data
@Builder
public class PriceAlert {
    private final int itemId;
    private final String itemName;
    private final AlertType type;
    private final long triggerPrice;
    private final double triggerPercentage;
    private boolean triggered;
    private Instant triggeredAt;
    private final AlertUrgency urgency;
    private final String message;
    private final List<String> recommendedActions;
    private final boolean autoExecute;       // Execute trade automatically
}

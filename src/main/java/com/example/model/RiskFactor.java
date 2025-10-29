package com.example.model;

import lombok.Builder;
import lombok.Data;

/**
 * A specific risk factor for a trade
 */
@Data
@Builder
public class RiskFactor {
    private final String name;
    private final String description;
    private final double impactScore;    // 0-100
    private final String mitigation;     // How to reduce this risk
}

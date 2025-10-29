package com.example.model;

import com.example.model.enums.RiskLevel;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Risk assessment for a trading opportunity
 */
@Data
@Builder
public class RiskAssessment {
    private final double riskScore;              // 0-100, higher = riskier
    private final List<RiskFactor> factors;
    private final long maxRecommendedCapital;
    private final double potentialLoss;
    private final double potentialGain;
    private final double riskRewardRatio;
    private final RiskLevel confidenceLevel;
    private final String mitigation;             // How to reduce risk
}

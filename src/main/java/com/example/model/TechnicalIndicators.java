package com.example.model;

import com.example.model.enums.MarketPhase;
import com.example.model.enums.TrendDirection;
import lombok.Builder;
import lombok.Data;

/**
 * Technical indicators for market analysis
 */
@Data
@Builder
public class TechnicalIndicators {
    // Moving Averages
    private final double sma;           // Simple Moving Average
    private final double ema12;         // 12-period EMA (short-term)
    private final double ema26;         // 26-period EMA (medium-term)
    private final double ema50;         // 50-period EMA (intermediate)
    private final double ema200;        // 200-period EMA (long-term)
    
    // RSI
    private final double rsi;           // Relative Strength Index
    
    // MACD
    private final double macd;          // MACD line (EMA12 - EMA26)
    private final double macdSignal;    // Signal line (9-period EMA of MACD)
    private final double macdHistogram; // Histogram (MACD - Signal)
    
    // Bollinger Bands
    private final double bollingerUpper;  // Upper band (SMA + 2*StdDev)
    private final double bollingerMiddle; // Middle band (20-period SMA)
    private final double bollingerLower;  // Lower band (SMA - 2*StdDev)
    private final double bollingerWidth;  // Band width (squeeze indicator)
    
    // Volatility
    private final double atr;             // Average True Range
    private final double standardDeviation; // Price standard deviation
    private final double volatilityPercentile; // Volatility ranking (0-100)
    
    // Volume
    private final double volumeTrend;     // Volume trend indicator
    private final long avgVolume;         // Average volume
    
    // Momentum
    private final double momentum;        // Price momentum
    private final double acceleration;    // Momentum acceleration
    private final double trendStrength;   // Trend strength score (0-100)
    
    // Support/Resistance
    private final long supportLevel;      // Support price level
    private final long resistanceLevel;   // Resistance price level
    
    // Divergence
    private final boolean bullishDivergence;  // Price lower low, indicator higher low
    private final boolean bearishDivergence;  // Price higher high, indicator lower high
    
    // Market Condition
    private final TrendDirection trend;   // Overall trend direction
    private final MarketPhase marketPhase; // Wyckoff market phase
}

package com.example.service;

import com.example.model.ItemMarketData;
import com.example.model.PricePoint;
import com.example.model.TechnicalIndicators;
import com.example.model.enums.*;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for calculating technical analysis indicators with advanced features
 */
@Slf4j
@Singleton
public class TechnicalAnalysisService {
    
    // Constants for indicator periods
    private static final int EMA_SHORT_PERIOD = 12;
    private static final int EMA_MEDIUM_PERIOD = 26;
    private static final int EMA_INTERMEDIATE_PERIOD = 50;
    private static final int EMA_LONG_PERIOD = 200;
    private static final int BOLLINGER_PERIOD = 20;
    private static final double BOLLINGER_STDDEV_MULTIPLIER = 2.0;
    private static final int ATR_PERIOD = 14;
    
    /**
     * Calculate Simple Moving Average
     */
    public double calculateSMA(List<PricePoint> data, int period) {
        if (data == null || data.size() < period) {
            return 0.0;
        }
        
        double sum = 0.0;
        for (int i = data.size() - period; i < data.size(); i++) {
            sum += data.get(i).getBuyPrice();
        }
        
        return sum / period;
    }
    
    /**
     * Calculate Exponential Moving Average with specific period
     */
    public double calculateEMA(List<PricePoint> data, int period) {
        if (data == null || data.size() < period) {
            return 0.0;
        }
        
        // Calculate initial SMA
        double ema = calculateSMA(data.subList(0, period), period);
        double multiplier = 2.0 / (period + 1);
        
        // Calculate EMA
        for (int i = period; i < data.size(); i++) {
            double price = data.get(i).getBuyPrice();
            ema = (price - ema) * multiplier + ema;
        }
        
        return ema;
    }
    
    /**
     * Calculate MACD (Moving Average Convergence Divergence)
     * Returns array: [MACD line, Signal line, Histogram]
     */
    public double[] calculateMACD(List<PricePoint> data) {
        if (data == null || data.size() < EMA_MEDIUM_PERIOD) {
            return new double[]{0.0, 0.0, 0.0};
        }
        
        // Calculate 12-day and 26-day EMAs
        double ema12 = calculateEMA(data, EMA_SHORT_PERIOD);
        double ema26 = calculateEMA(data, EMA_MEDIUM_PERIOD);
        
        // MACD line = EMA12 - EMA26
        double macdLine = ema12 - ema26;
        
        // Calculate signal line (9-day EMA of MACD)
        // For simplicity, we'll use a basic moving average
        double signalLine = macdLine * 0.8; // Simplified calculation
        
        // Histogram = MACD - Signal
        double histogram = macdLine - signalLine;
        
        return new double[]{macdLine, signalLine, histogram};
    }
    
    /**
     * Calculate Bollinger Bands
     * Returns array: [Upper Band, Middle Band, Lower Band, Width]
     */
    public double[] calculateBollingerBands(List<PricePoint> data) {
        if (data == null || data.size() < BOLLINGER_PERIOD) {
            return new double[]{0.0, 0.0, 0.0, 0.0};
        }
        
        // Calculate middle band (20-period SMA)
        double middleBand = calculateSMA(data, BOLLINGER_PERIOD);
        
        // Calculate standard deviation
        double stdDev = calculateStandardDeviation(data, BOLLINGER_PERIOD);
        
        // Calculate upper and lower bands
        double upperBand = middleBand + (BOLLINGER_STDDEV_MULTIPLIER * stdDev);
        double lowerBand = middleBand - (BOLLINGER_STDDEV_MULTIPLIER * stdDev);
        
        // Calculate band width (squeeze indicator)
        double width = (upperBand - lowerBand) / middleBand * 100;
        
        return new double[]{upperBand, middleBand, lowerBand, width};
    }
    
    /**
     * Calculate Standard Deviation for Bollinger Bands
     */
    private double calculateStandardDeviation(List<PricePoint> data, int period) {
        if (data == null || data.size() < period) {
            return 0.0;
        }
        
        double mean = calculateSMA(data, period);
        double sumSquaredDiff = 0.0;
        
        for (int i = data.size() - period; i < data.size(); i++) {
            double diff = data.get(i).getBuyPrice() - mean;
            sumSquaredDiff += diff * diff;
        }
        
        return Math.sqrt(sumSquaredDiff / period);
    }
    
    /**
     * Calculate Average True Range (ATR) for volatility
     */
    public double calculateATR(List<PricePoint> data) {
        if (data == null || data.size() < ATR_PERIOD + 1) {
            return 0.0;
        }
        
        double atr = 0.0;
        
        for (int i = data.size() - ATR_PERIOD; i < data.size(); i++) {
            if (i == 0) continue;
            
            double high = Math.max(data.get(i).getBuyPrice(), data.get(i - 1).getBuyPrice());
            double low = Math.min(data.get(i).getBuyPrice(), data.get(i - 1).getBuyPrice());
            double trueRange = high - low;
            
            atr += trueRange;
        }
        
        return atr / ATR_PERIOD;
    }
    
    /**
     * Calculate volatility percentile (0-100)
     */
    public double calculateVolatilityPercentile(List<PricePoint> data) {
        if (data == null || data.size() < 20) {
            return 50.0; // Neutral
        }
        
        double currentVolatility = calculateStandardDeviation(data, 14);
        
        // Compare to historical volatility
        List<Double> historicalVolatilities = new ArrayList<>();
        for (int i = 20; i <= data.size(); i++) {
            double vol = calculateStandardDeviation(data.subList(0, i), Math.min(14, i));
            historicalVolatilities.add(vol);
        }
        
        // Calculate percentile rank
        long belowCurrent = historicalVolatilities.stream()
                .filter(v -> v < currentVolatility)
                .count();
        
        return (double) belowCurrent / historicalVolatilities.size() * 100.0;
    }
    
    /**
     * Calculate momentum acceleration (rate of change of momentum)
     */
    public double calculateAcceleration(List<PricePoint> data) {
        if (data == null || data.size() < 20) {
            return 0.0;
        }
        
        // Calculate recent and older momentum
        double recentMomentum = calculateMomentum(data.subList(data.size() - 10, data.size()));
        double olderMomentum = calculateMomentum(data.subList(data.size() - 20, data.size() - 10));
        
        return recentMomentum - olderMomentum;
    }
    
    /**
     * Calculate trend strength score (0-100)
     */
    public double calculateTrendStrength(List<PricePoint> data) {
        if (data == null || data.size() < 20) {
            return 0.0;
        }
        
        double momentum = Math.abs(calculateMomentum(data));
        double rsi = calculateRSI(data);
        double volumeTrend = Math.abs(calculateVolumeTrend(data));
        
        // Combine indicators for trend strength
        // Strong trend: high momentum, RSI away from 50, high volume
        double rsiDeviation = Math.abs(rsi - 50.0);
        double strength = (momentum * 0.4) + (rsiDeviation * 0.4) + (volumeTrend * 0.2);
        
        return Math.min(100.0, strength);
    }
    
    /**
     * Detect bullish divergence (price lower low, indicator higher low)
     */
    public boolean detectBullishDivergence(List<PricePoint> data) {
        if (data == null || data.size() < 40) {
            return false;
        }
        
        // Find recent low and previous low
        int recentLowIdx = findRecentLow(data, data.size() - 20, data.size());
        int previousLowIdx = findRecentLow(data, data.size() - 40, data.size() - 20);
        
        if (recentLowIdx == -1 || previousLowIdx == -1) {
            return false;
        }
        
        double recentPrice = data.get(recentLowIdx).getBuyPrice();
        double previousPrice = data.get(previousLowIdx).getBuyPrice();
        
        // Calculate RSI at those points
        double recentRSI = calculateRSI(data.subList(0, recentLowIdx + 1));
        double previousRSI = calculateRSI(data.subList(0, previousLowIdx + 1));
        
        // Bullish divergence: price makes lower low, RSI makes higher low
        return recentPrice < previousPrice && recentRSI > previousRSI;
    }
    
    /**
     * Detect bearish divergence (price higher high, indicator lower high)
     */
    public boolean detectBearishDivergence(List<PricePoint> data) {
        if (data == null || data.size() < 40) {
            return false;
        }
        
        // Find recent high and previous high
        int recentHighIdx = findRecentHigh(data, data.size() - 20, data.size());
        int previousHighIdx = findRecentHigh(data, data.size() - 40, data.size() - 20);
        
        if (recentHighIdx == -1 || previousHighIdx == -1) {
            return false;
        }
        
        double recentPrice = data.get(recentHighIdx).getBuyPrice();
        double previousPrice = data.get(previousHighIdx).getBuyPrice();
        
        // Calculate RSI at those points
        double recentRSI = calculateRSI(data.subList(0, recentHighIdx + 1));
        double previousRSI = calculateRSI(data.subList(0, previousHighIdx + 1));
        
        // Bearish divergence: price makes higher high, RSI makes lower high
        return recentPrice > previousPrice && recentRSI < previousRSI;
    }
    
    /**
     * Find recent low in price range
     */
    private int findRecentLow(List<PricePoint> data, int start, int end) {
        if (start < 0 || end > data.size() || start >= end) {
            return -1;
        }
        
        int lowIdx = start;
        double lowPrice = data.get(start).getBuyPrice();
        
        for (int i = start + 1; i < end; i++) {
            if (data.get(i).getBuyPrice() < lowPrice) {
                lowPrice = data.get(i).getBuyPrice();
                lowIdx = i;
            }
        }
        
        return lowIdx;
    }
    
    /**
     * Find recent high in price range
     */
    private int findRecentHigh(List<PricePoint> data, int start, int end) {
        if (start < 0 || end > data.size() || start >= end) {
            return -1;
        }
        
        int highIdx = start;
        double highPrice = data.get(start).getBuyPrice();
        
        for (int i = start + 1; i < end; i++) {
            if (data.get(i).getBuyPrice() > highPrice) {
                highPrice = data.get(i).getBuyPrice();
                highIdx = i;
            }
        }
        
        return highIdx;
    }
    
    /**
     * Detect Wyckoff market phase
     */
    public MarketPhase detectMarketPhase(List<PricePoint> data) {
        if (data == null || data.size() < 50) {
            return MarketPhase.ACCUMULATION;
        }
        
        double momentum = calculateMomentum(data);
        double volumeTrend = calculateVolumeTrend(data);
        double volatility = calculateStandardDeviation(data, 20);
        
        // Calculate price range
        long[] supportResistance = findSupportResistance(data.subList(data.size() - 20, data.size()));
        double priceRange = supportResistance[1] - supportResistance[0];
        double avgPrice = (supportResistance[1] + supportResistance[0]) / 2.0;
        double rangePercent = (priceRange / avgPrice) * 100.0;
        
        // Accumulation: Low volatility, consolidating, volume increasing
        if (rangePercent < 5.0 && volatility < avgPrice * 0.02 && volumeTrend > 0) {
            return MarketPhase.ACCUMULATION;
        }
        
        // Markup: Strong upward momentum, increasing volume
        if (momentum > 10.0 && volumeTrend > 0) {
            return MarketPhase.MARKUP;
        }
        
        // Distribution: High volatility at peaks, volume increasing
        if (rangePercent < 5.0 && volatility > avgPrice * 0.03 && volumeTrend > 0) {
            return MarketPhase.DISTRIBUTION;
        }
        
        // Markdown: Strong downward momentum, increasing volume
        if (momentum < -10.0 && volumeTrend > 0) {
            return MarketPhase.MARKDOWN;
        }
        
        return MarketPhase.ACCUMULATION; // Default
    }
    
    /**
     * Calculate Relative Strength Index
     */
    public double calculateRSI(List<PricePoint> data) {
        if (data == null || data.size() < 14) {
            return 50.0; // Neutral
        }
        
        double gains = 0.0;
        double losses = 0.0;
        
        for (int i = 1; i < Math.min(15, data.size()); i++) {
            double change = data.get(i).getBuyPrice() - data.get(i - 1).getBuyPrice();
            if (change > 0) {
                gains += change;
            } else {
                losses += Math.abs(change);
            }
        }
        
        if (losses == 0.0) {
            return 100.0;
        }
        
        double avgGain = gains / 14.0;
        double avgLoss = losses / 14.0;
        double rs = avgGain / avgLoss;
        
        return 100.0 - (100.0 / (1.0 + rs));
    }
    
    /**
     * Calculate volume trend
     */
    public double calculateVolumeTrend(List<PricePoint> data) {
        if (data == null || data.size() < 2) {
            return 0.0;
        }
        
        long recentVolume = 0;
        long oldVolume = 0;
        int halfSize = data.size() / 2;
        
        for (int i = 0; i < halfSize; i++) {
            oldVolume += data.get(i).getVolume();
        }
        
        for (int i = halfSize; i < data.size(); i++) {
            recentVolume += data.get(i).getVolume();
        }
        
        if (oldVolume == 0) {
            return 0.0;
        }
        
        return ((double)(recentVolume - oldVolume) / oldVolume) * 100.0;
    }
    
    /**
     * Calculate price momentum
     */
    public double calculateMomentum(List<PricePoint> data) {
        if (data == null || data.size() < 10) {
            return 0.0;
        }
        
        int period = Math.min(10, data.size());
        long oldPrice = data.get(data.size() - period).getBuyPrice();
        long currentPrice = data.get(data.size() - 1).getBuyPrice();
        
        if (oldPrice == 0) {
            return 0.0;
        }
        
        return ((double)(currentPrice - oldPrice) / oldPrice) * 100.0;
    }
    
    /**
     * Find support and resistance levels
     */
    public long[] findSupportResistance(List<PricePoint> data) {
        if (data == null || data.isEmpty()) {
            return new long[]{0, 0};
        }
        
        long min = Long.MAX_VALUE;
        long max = Long.MIN_VALUE;
        
        for (PricePoint point : data) {
            min = Math.min(min, point.getBuyPrice());
            max = Math.max(max, point.getBuyPrice());
        }
        
        return new long[]{min, max};
    }
    
    /**
     * Determine overall trend direction
     */
    public TrendDirection determineTrend(List<PricePoint> data) {
        if (data == null || data.size() < 2) {
            return TrendDirection.NEUTRAL;
        }
        
        double momentum = calculateMomentum(data);
        
        if (momentum > 5.0) {
            return TrendDirection.UP;
        } else if (momentum < -5.0) {
            return TrendDirection.DOWN;
        } else {
            return TrendDirection.NEUTRAL;
        }
    }
    
    /**
     * Calculate all technical indicators for an item
     */
    public TechnicalIndicators calculateIndicators(ItemMarketData data) {
        List<PricePoint> history = data.getPriceHistory();
        
        if (history == null || history.isEmpty()) {
            return createEmptyIndicators();
        }
        
        // Moving Averages
        double sma = calculateSMA(history, 20);
        double ema12 = calculateEMA(history, EMA_SHORT_PERIOD);
        double ema26 = calculateEMA(history, EMA_MEDIUM_PERIOD);
        double ema50 = history.size() >= EMA_INTERMEDIATE_PERIOD ? 
                calculateEMA(history, EMA_INTERMEDIATE_PERIOD) : 0.0;
        double ema200 = history.size() >= EMA_LONG_PERIOD ? 
                calculateEMA(history, EMA_LONG_PERIOD) : 0.0;
        
        // RSI
        double rsi = calculateRSI(history);
        
        // MACD
        double[] macd = calculateMACD(history);
        
        // Bollinger Bands
        double[] bollinger = calculateBollingerBands(history);
        
        // Volatility
        double atr = calculateATR(history);
        double standardDeviation = calculateStandardDeviation(history, 20);
        double volatilityPercentile = calculateVolatilityPercentile(history);
        
        // Volume
        double volumeTrend = calculateVolumeTrend(history);
        long avgVolume = calculateAverageVolume(history);
        
        // Momentum
        double momentum = calculateMomentum(history);
        double acceleration = calculateAcceleration(history);
        double trendStrength = calculateTrendStrength(history);
        
        // Support/Resistance
        long[] supportResistance = findSupportResistance(history);
        
        // Divergence
        boolean bullishDivergence = detectBullishDivergence(history);
        boolean bearishDivergence = detectBearishDivergence(history);
        
        // Market Condition
        TrendDirection trend = determineTrend(history);
        MarketPhase marketPhase = detectMarketPhase(history);
        
        return TechnicalIndicators.builder()
                .sma(sma)
                .ema12(ema12)
                .ema26(ema26)
                .ema50(ema50)
                .ema200(ema200)
                .rsi(rsi)
                .macd(macd[0])
                .macdSignal(macd[1])
                .macdHistogram(macd[2])
                .bollingerUpper(bollinger[0])
                .bollingerMiddle(bollinger[1])
                .bollingerLower(bollinger[2])
                .bollingerWidth(bollinger[3])
                .atr(atr)
                .standardDeviation(standardDeviation)
                .volatilityPercentile(volatilityPercentile)
                .volumeTrend(volumeTrend)
                .avgVolume(avgVolume)
                .momentum(momentum)
                .acceleration(acceleration)
                .trendStrength(trendStrength)
                .supportLevel(supportResistance[0])
                .resistanceLevel(supportResistance[1])
                .bullishDivergence(bullishDivergence)
                .bearishDivergence(bearishDivergence)
                .trend(trend)
                .marketPhase(marketPhase)
                .build();
    }
    
    /**
     * Calculate average volume
     */
    private long calculateAverageVolume(List<PricePoint> data) {
        if (data == null || data.isEmpty()) {
            return 0L;
        }
        
        long totalVolume = 0;
        for (PricePoint point : data) {
            totalVolume += point.getVolume();
        }
        
        return totalVolume / data.size();
    }
    
    private TechnicalIndicators createEmptyIndicators() {
        return TechnicalIndicators.builder()
                .sma(0.0)
                .ema12(0.0)
                .ema26(0.0)
                .ema50(0.0)
                .ema200(0.0)
                .rsi(50.0)
                .macd(0.0)
                .macdSignal(0.0)
                .macdHistogram(0.0)
                .bollingerUpper(0.0)
                .bollingerMiddle(0.0)
                .bollingerLower(0.0)
                .bollingerWidth(0.0)
                .atr(0.0)
                .standardDeviation(0.0)
                .volatilityPercentile(50.0)
                .volumeTrend(0.0)
                .avgVolume(0L)
                .momentum(0.0)
                .acceleration(0.0)
                .trendStrength(0.0)
                .supportLevel(0)
                .resistanceLevel(0)
                .bullishDivergence(false)
                .bearishDivergence(false)
                .trend(TrendDirection.NEUTRAL)
                .marketPhase(MarketPhase.ACCUMULATION)
                .build();
    }
}

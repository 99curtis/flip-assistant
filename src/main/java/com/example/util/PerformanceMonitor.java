package com.example.util;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Performance monitoring utility for tracking execution times and identifying bottlenecks
 * Helps ensure real-time monitoring stays under 5ms target
 */
@Slf4j
public class PerformanceMonitor {
    
    private static final PerformanceMonitor INSTANCE = new PerformanceMonitor();
    
    // Track execution times for different operations
    private final ConcurrentHashMap<String, OperationStats> operationStats = new ConcurrentHashMap<>();
    
    // Performance thresholds
    private static final long GAMETICK_TARGET_MS = 5;
    private static final long WARNING_THRESHOLD_MS = 3;
    
    // Global counters
    private final AtomicLong totalTicksProcessed = new AtomicLong(0);
    private final AtomicLong slowTicksCount = new AtomicLong(0);
    
    private PerformanceMonitor() {
        // Singleton
    }
    
    public static PerformanceMonitor getInstance() {
        return INSTANCE;
    }
    
    /**
     * Start timing an operation
     */
    public long startOperation(String operationName) {
        return System.nanoTime();
    }
    
    /**
     * End timing an operation and record stats
     */
    public void endOperation(String operationName, long startTimeNanos) {
        long elapsedNanos = System.nanoTime() - startTimeNanos;
        long elapsedMs = elapsedNanos / 1_000_000;
        
        OperationStats stats = operationStats.computeIfAbsent(
                operationName, k -> new OperationStats());
        
        stats.recordExecution(elapsedMs);
        
        // Warn if operation is slow
        if (elapsedMs > WARNING_THRESHOLD_MS) {
            log.warn("Slow operation: {} took {}ms (target: <{}ms)", 
                    operationName, elapsedMs, GAMETICK_TARGET_MS);
        }
    }
    
    /**
     * Record a game tick execution
     */
    public void recordGameTick(long elapsedMs) {
        totalTicksProcessed.incrementAndGet();
        
        if (elapsedMs > GAMETICK_TARGET_MS) {
            slowTicksCount.incrementAndGet();
            
            if (slowTicksCount.get() % 10 == 0) {
                log.warn("Performance warning: {} slow ticks out of {} total ({}%)",
                        slowTicksCount.get(), 
                        totalTicksProcessed.get(),
                        (slowTicksCount.get() * 100.0 / totalTicksProcessed.get()));
            }
        }
    }
    
    /**
     * Get performance report
     */
    public PerformanceReport getReport() {
        return new PerformanceReport(
                totalTicksProcessed.get(),
                slowTicksCount.get(),
                operationStats
        );
    }
    
    /**
     * Log performance summary
     */
    public void logPerformanceSummary() {
        long total = totalTicksProcessed.get();
        long slow = slowTicksCount.get();
        
        if (total == 0) {
            log.info("No performance data collected yet");
            return;
        }
        
        double slowPercent = (slow * 100.0) / total;
        
        log.info("=== Performance Summary ===");
        log.info("Total ticks processed: {}", total);
        log.info("Slow ticks (>{}ms): {} ({:.2f}%)", GAMETICK_TARGET_MS, slow, slowPercent);
        
        if (slowPercent > 10.0) {
            log.warn("PERFORMANCE ISSUE: More than 10% of ticks are slow - optimization needed");
        } else if (slowPercent > 5.0) {
            log.warn("Performance degradation detected - consider optimization");
        } else {
            log.info("Performance is within acceptable range");
        }
        
        // Log top 5 slowest operations
        log.info("=== Top Operations by Average Time ===");
        operationStats.entrySet().stream()
                .sorted((e1, e2) -> Long.compare(e2.getValue().getAverageMs(), e1.getValue().getAverageMs()))
                .limit(5)
                .forEach(entry -> {
                    OperationStats stats = entry.getValue();
                    log.info("  {}: avg={}ms, max={}ms, count={}",
                            entry.getKey(),
                            stats.getAverageMs(),
                            stats.getMaxMs(),
                            stats.getCount());
                });
    }
    
    /**
     * Reset all statistics
     */
    public void reset() {
        totalTicksProcessed.set(0);
        slowTicksCount.set(0);
        operationStats.clear();
        log.info("Performance monitor reset");
    }
    
    /**
     * Check if performance is acceptable
     */
    public boolean isPerformanceAcceptable() {
        long total = totalTicksProcessed.get();
        if (total < 100) {
            return true; // Not enough data
        }
        
        double slowPercent = (slowTicksCount.get() * 100.0) / total;
        return slowPercent < 5.0;
    }
    
    /**
     * Statistics for a specific operation
     */
    private static class OperationStats {
        private final AtomicLong totalExecutions = new AtomicLong(0);
        private final AtomicLong totalTimeMs = new AtomicLong(0);
        private volatile long maxMs = 0;
        private volatile long minMs = Long.MAX_VALUE;
        
        void recordExecution(long elapsedMs) {
            totalExecutions.incrementAndGet();
            totalTimeMs.addAndGet(elapsedMs);
            
            if (elapsedMs > maxMs) {
                maxMs = elapsedMs;
            }
            if (elapsedMs < minMs) {
                minMs = elapsedMs;
            }
        }
        
        long getCount() {
            return totalExecutions.get();
        }
        
        long getAverageMs() {
            long count = totalExecutions.get();
            return count > 0 ? totalTimeMs.get() / count : 0;
        }
        
        long getMaxMs() {
            return maxMs;
        }
    }
    
    /**
     * Performance report data
     */
    public static class PerformanceReport {
        public final long totalTicks;
        public final long slowTicks;
        public final double slowTickPercent;
        public final ConcurrentHashMap<String, OperationStats> operationStats;
        
        PerformanceReport(long totalTicks, long slowTicks, 
                         ConcurrentHashMap<String, OperationStats> operationStats) {
            this.totalTicks = totalTicks;
            this.slowTicks = slowTicks;
            this.slowTickPercent = totalTicks > 0 ? (slowTicks * 100.0) / totalTicks : 0;
            this.operationStats = operationStats;
        }
        
        public boolean isHealthy() {
            return slowTickPercent < 5.0;
        }
        
        public String getSummary() {
            return String.format("Performance: %d/%d slow ticks (%.2f%%)", 
                    slowTicks, totalTicks, slowTickPercent);
        }
    }
}

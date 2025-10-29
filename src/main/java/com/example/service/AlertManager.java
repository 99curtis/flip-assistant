package com.example.service;

import com.example.model.Alert;
import com.example.model.FlipPosition;
import com.example.model.TradingSignal;
import com.example.model.enums.AlertType;
import com.example.model.enums.AlertUrgency;
import com.example.model.enums.SignalType;
import com.example.model.enums.SignalUrgency;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Singleton;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Manages alert notifications and delivery
 */
@Slf4j
@Singleton
public class AlertManager {
    
    private final Queue<Alert> alertQueue = new ConcurrentLinkedQueue<>();
    private final List<Alert> alertHistory = new CopyOnWriteArrayList<>();
    private final Map<String, Long> alertCooldowns = new HashMap<>();
    
    // Configuration
    private static final int MAX_HISTORY_SIZE = 100;
    private static final long COOLDOWN_SECONDS = 300; // 5 minutes default
    
    /**
     * Send an immediate alert
     */
    public void sendImmediateAlert(String message, AlertType type, AlertUrgency urgency) {
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(type)
                .urgency(urgency)
                .title(generateTitle(type, urgency))
                .message(message)
                .itemId(0)
                .itemName("")
                .recommendedActions(Collections.emptyList())
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile(getSoundFileForUrgency(urgency))
                .autoExecute(false)
                .positionId(0)
                .build();
        
        queueAlert(alert);
    }
    
    /**
     * Send a buy alert based on trading signal
     */
    public void sendBuyAlert(TradingSignal signal) {
        if (signal.getType() != SignalType.BUY) {
            return;
        }
        
        // Check cooldown
        String cooldownKey = "BUY_" + signal.getItemId();
        if (isOnCooldown(cooldownKey)) {
            log.debug("Buy alert for {} is on cooldown", signal.getItemName());
            return;
        }
        
        String title = String.format("🟢 BUY: %s", signal.getItemName());
        String message = String.format(
                "BUY %d x %s at %,d gp\nExpected profit: %,d gp (%.1f%%)\n%s",
                signal.getRecommendedQuantity(),
                signal.getItemName(),
                signal.getRecommendedBuyPrice(),
                (long)signal.getExpectedProfitGP(),
                signal.getExpectedProfitPercent(),
                signal.getReasoning()
        );
        
        AlertUrgency alertUrgency = convertSignalUrgencyToAlertUrgency(signal.getUrgency());
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.BUY_SIGNAL)
                .urgency(alertUrgency)
                .title(title)
                .message(message)
                .itemId(signal.getItemId())
                .itemName(signal.getItemName())
                .recommendedActions(signal.getActionItems())
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile(getSoundFileForUrgency(alertUrgency))
                .autoExecute(false)
                .positionId(0)
                .build();
        
        queueAlert(alert);
        setCooldown(cooldownKey, COOLDOWN_SECONDS);
    }
    
    /**
     * Send a sell alert based on trading signal
     */
    public void sendSellAlert(TradingSignal signal) {
        if (signal.getType() != SignalType.SELL) {
            return;
        }
        
        String title = String.format("🔵 SELL: %s", signal.getItemName());
        String message = String.format(
                "SELL %d x %s at %,d gp\nProfit: %,d gp (%.1f%%)",
                signal.getRecommendedQuantity(),
                signal.getItemName(),
                signal.getRecommendedSellPrice(),
                (long)signal.getExpectedProfitGP(),
                signal.getExpectedProfitPercent()
        );
        
        AlertUrgency alertUrgency = convertSignalUrgencyToAlertUrgency(signal.getUrgency());
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.SELL_SIGNAL)
                .urgency(alertUrgency)
                .title(title)
                .message(message)
                .itemId(signal.getItemId())
                .itemName(signal.getItemName())
                .recommendedActions(signal.getActionItems())
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile(getSoundFileForUrgency(alertUrgency))
                .autoExecute(false)
                .positionId(0)
                .build();
        
        queueAlert(alert);
    }
    
    /**
     * Send an exit alert for a position
     */
    public void sendExitAlert(FlipPosition position, String reason) {
        String title = String.format("⚠️ EXIT: %s", position.getItemName());
        String message = String.format(
                "%s\nCurrent: %,d gp\nP/L: %,d gp (%.1f%%)",
                reason,
                position.getCurrentMarketPrice(),
                (long)position.getCurrentProfitGP(),
                position.getCurrentProfitPercent()
        );
        
        List<String> actions = new ArrayList<>();
        actions.add(String.format("SELL %d x %s", position.getQuantity(), position.getItemName()));
        actions.add(String.format("Exit at: %,d gp", position.getCurrentMarketPrice()));
        
        AlertUrgency urgency = position.isStopLossTriggered() ? 
                AlertUrgency.CRITICAL : AlertUrgency.HIGH;
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.EXIT_SIGNAL)
                .urgency(urgency)
                .title(title)
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .recommendedActions(actions)
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile(getSoundFileForUrgency(urgency))
                .autoExecute(false)
                .positionId(position.getItemId())
                .build();
        
        queueAlert(alert);
    }
    
    /**
     * Send stop-loss alert
     */
    public void sendStopLossAlert(FlipPosition position) {
        String title = String.format("🔴 STOP-LOSS: %s", position.getItemName());
        String message = String.format(
                "⚠️ STOP-LOSS TRIGGERED!\n" +
                "Price: %,d gp (Stop-loss: %,d gp)\n" +
                "Loss: %,d gp (%.1f%%)\n" +
                "EXIT IMMEDIATELY to limit damage!",
                position.getCurrentMarketPrice(),
                position.getStopLossPrice(),
                (long)Math.abs(position.getCurrentProfitGP()),
                Math.abs(position.getCurrentProfitPercent())
        );
        
        List<String> actions = new ArrayList<>();
        actions.add("⚠️ STOP-LOSS HIT");
        actions.add(String.format("SELL %d x %s NOW", position.getQuantity(), position.getItemName()));
        actions.add(String.format("Loss: %,d gp (%.1f%%)", 
                (long)Math.abs(position.getCurrentProfitGP()),
                Math.abs(position.getCurrentProfitPercent())));
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.STOP_LOSS)
                .urgency(AlertUrgency.CRITICAL)
                .title(title)
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .recommendedActions(actions)
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile("critical_alert.wav")
                .autoExecute(false)
                .positionId(position.getItemId())
                .build();
        
        queueAlert(alert);
    }
    
    /**
     * Send take-profit alert
     */
    public void sendTakeProfitAlert(FlipPosition position) {
        String title = String.format("🎯 TAKE-PROFIT: %s", position.getItemName());
        String message = String.format(
                "🎯 TARGET REACHED!\n" +
                "Price: %,d gp (Target: %,d gp)\n" +
                "Profit: %,d gp (%.1f%%)\n" +
                "Sell now to secure your profit!",
                position.getCurrentMarketPrice(),
                position.getTakeProfitPrice(),
                (long)position.getCurrentProfitGP(),
                position.getCurrentProfitPercent()
        );
        
        List<String> actions = new ArrayList<>();
        actions.add(String.format("SELL %d x %s", position.getQuantity(), position.getItemName()));
        actions.add(String.format("Target hit: %,d gp", position.getTakeProfitPrice()));
        actions.add(String.format("Profit: %,d gp (%.1f%%)", 
                (long)position.getCurrentProfitGP(),
                position.getCurrentProfitPercent()));
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.TAKE_PROFIT)
                .urgency(AlertUrgency.HIGH)
                .title(title)
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .recommendedActions(actions)
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile("success_alert.wav")
                .autoExecute(false)
                .positionId(position.getItemId())
                .build();
        
        queueAlert(alert);
    }
    
    /**
     * Send urgent opportunity alert
     */
    public void sendUrgentOpportunityAlert(TradingSignal signal) {
        String title = String.format("⏰ URGENT: %s", signal.getItemName());
        String message = String.format(
                "⏰ Time-sensitive opportunity!\n" +
                "%s\n" +
                "Expected profit: %,d gp (%.1f%%)\n" +
                "Window: %s remaining",
                signal.getReasoning(),
                (long)signal.getExpectedProfitGP(),
                signal.getExpectedProfitPercent(),
                formatTimeWindow(signal.getValidUntil())
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.BUY_SIGNAL)
                .urgency(AlertUrgency.CRITICAL)
                .title(title)
                .message(message)
                .itemId(signal.getItemId())
                .itemName(signal.getItemName())
                .recommendedActions(signal.getActionItems())
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile("urgent_alert.wav")
                .autoExecute(false)
                .positionId(0)
                .build();
        
        queueAlert(alert);
    }
    
    /**
     * Send market reversal alert
     */
    public void sendMarketReversalAlert(FlipPosition position) {
        String title = String.format("📉 REVERSAL: %s", position.getItemName());
        String message = String.format(
                "Market reversal detected!\n" +
                "Consider exiting position\n" +
                "Current P/L: %,d gp (%.1f%%)",
                (long)position.getCurrentProfitGP(),
                position.getCurrentProfitPercent()
        );
        
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.MARKET_REVERSAL)
                .urgency(AlertUrgency.HIGH)
                .title(title)
                .message(message)
                .itemId(position.getItemId())
                .itemName(position.getItemName())
                .recommendedActions(Collections.singletonList("Consider exiting position"))
                .createdAt(Instant.now())
                .acknowledged(false)
                .playSound(true)
                .soundFile(getSoundFileForUrgency(AlertUrgency.HIGH))
                .autoExecute(false)
                .positionId(position.getItemId())
                .build();
        
        queueAlert(alert);
    }
    
    /**
     * Queue an alert with priority handling
     */
    public void queueAlert(Alert alert) {
        // Check for duplicate alerts
        if (isDuplicateAlert(alert)) {
            log.debug("Duplicate alert suppressed: {}", alert.getTitle());
            return;
        }
        
        alertQueue.offer(alert);
        addToHistory(alert);
        
        log.info("Alert queued: [{}] {}", alert.getUrgency(), alert.getTitle());
    }
    
    /**
     * Process alert queue and return alerts to display
     */
    public List<Alert> processAlertQueue() {
        // Process alerts by priority
        List<Alert> allAlerts = new ArrayList<>(alertQueue);
        alertQueue.clear();
        
        // Sort by urgency (CRITICAL first)
        allAlerts.sort((a1, a2) -> {
            int urgencyCompare = compareUrgency(a1.getUrgency(), a2.getUrgency());
            if (urgencyCompare != 0) {
                return urgencyCompare;
            }
            // If same urgency, older alerts first
            return a1.getCreatedAt().compareTo(a2.getCreatedAt());
        });
        
        // Return up to 10 highest priority alerts
        return allAlerts.stream()
                .limit(10)
                .collect(Collectors.toList());
    }
    
    /**
     * Get pending alerts count
     */
    public int getPendingAlertCount() {
        return alertQueue.size();
    }
    
    /**
     * Get alert history
     */
    public List<Alert> getAlertHistory(int limit) {
        return alertHistory.stream()
                .limit(limit)
                .collect(Collectors.toList());
    }
    
    /**
     * Get unacknowledged alerts
     */
    public List<Alert> getUnacknowledgedAlerts() {
        return alertHistory.stream()
                .filter(alert -> !alert.isAcknowledged())
                .collect(Collectors.toList());
    }
    
    /**
     * Acknowledge an alert
     */
    public void acknowledgeAlert(String alertId) {
        alertHistory.stream()
                .filter(alert -> alert.getId().equals(alertId))
                .findFirst()
                .ifPresent(alert -> {
                    alert.setAcknowledged(true);
                    alert.setAcknowledgedAt(Instant.now());
                    log.debug("Alert acknowledged: {}", alert.getTitle());
                });
    }
    
    /**
     * Clear all acknowledged alerts from history
     */
    public void clearAcknowledgedAlerts() {
        alertHistory.removeIf(Alert::isAcknowledged);
    }
    
    /**
     * Clear all alerts
     */
    public void clearAllAlerts() {
        alertQueue.clear();
        alertHistory.clear();
        alertCooldowns.clear();
    }
    
    // Private helper methods
    
    private void addToHistory(Alert alert) {
        alertHistory.add(0, alert); // Add to beginning
        
        // Maintain history size limit
        while (alertHistory.size() > MAX_HISTORY_SIZE) {
            alertHistory.remove(alertHistory.size() - 1);
        }
    }
    
    private boolean isDuplicateAlert(Alert alert) {
        // Check recent history for similar alerts (within last 5 minutes)
        long fiveMinutesAgo = Instant.now().getEpochSecond() - 300;
        
        return alertHistory.stream()
                .filter(existing -> existing.getCreatedAt().getEpochSecond() > fiveMinutesAgo)
                .anyMatch(existing -> 
                        existing.getType() == alert.getType() &&
                        existing.getItemId() == alert.getItemId() &&
                        existing.getUrgency() == alert.getUrgency());
    }
    
    private boolean isOnCooldown(String key) {
        Long lastSent = alertCooldowns.get(key);
        if (lastSent == null) {
            return false;
        }
        
        long elapsed = Instant.now().getEpochSecond() - lastSent;
        return elapsed < COOLDOWN_SECONDS;
    }
    
    private void setCooldown(String key, long seconds) {
        alertCooldowns.put(key, Instant.now().getEpochSecond());
    }
    
    private int compareUrgency(AlertUrgency u1, AlertUrgency u2) {
        // Higher urgency first (CRITICAL = 0, LOW = 3)
        return Integer.compare(getUrgencyPriority(u1), getUrgencyPriority(u2));
    }
    
    private int getUrgencyPriority(AlertUrgency urgency) {
        switch (urgency) {
            case CRITICAL: return 0;
            case HIGH: return 1;
            case MEDIUM: return 2;
            case LOW: return 3;
            default: return 4;
        }
    }
    
    private String getSoundFileForUrgency(AlertUrgency urgency) {
        switch (urgency) {
            case CRITICAL:
                return "critical_alert.wav";
            case HIGH:
                return "high_alert.wav";
            case MEDIUM:
                return "medium_alert.wav";
            case LOW:
            default:
                return "low_alert.wav";
        }
    }
    
    private String generateTitle(AlertType type, AlertUrgency urgency) {
        String prefix = urgency == AlertUrgency.CRITICAL ? "⚠️ " : "";
        return prefix + type.toString().replace("_", " ");
    }
    
    private String formatTimeWindow(Instant validUntil) {
        long secondsRemaining = validUntil.getEpochSecond() - Instant.now().getEpochSecond();
        
        if (secondsRemaining < 60) {
            return secondsRemaining + " seconds";
        } else if (secondsRemaining < 3600) {
            return (secondsRemaining / 60) + " minutes";
        } else {
            return (secondsRemaining / 3600) + " hours";
        }
    }
    
    /**
     * Convert SignalUrgency to AlertUrgency
     */
    private AlertUrgency convertSignalUrgencyToAlertUrgency(SignalUrgency signalUrgency) {
        switch (signalUrgency) {
            case IMMEDIATE:
                return AlertUrgency.CRITICAL;
            case HIGH:
                return AlertUrgency.HIGH;
            case MEDIUM:
                return AlertUrgency.MEDIUM;
            case LOW:
            default:
                return AlertUrgency.LOW;
        }
    }
    
    /**
     * Get recent alerts (alias for getAlertHistory for UI compatibility)
     */
    public List<Alert> getRecentAlerts(int limit) {
        return getAlertHistory(limit);
    }
}

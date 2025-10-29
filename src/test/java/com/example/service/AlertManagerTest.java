package com.example.service;

import com.example.model.Alert;
import com.example.model.FlipPosition;
import com.example.model.TradingSignal;
import com.example.model.enums.*;
import org.junit.Before;
import org.junit.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class AlertManagerTest {
    
    private AlertManager alertManager;
    
    @Before
    public void setUp() {
        alertManager = new AlertManager();
    }
    
    @Test
    public void testSendBuyAlert_CreatesAlert() {
        // Given: A BUY signal
        TradingSignal signal = TradingSignal.builder()
                .type(SignalType.BUY)
                .itemId(4151)
                .itemName("Abyssal whip")
                .recommendedBuyPrice(2500000)
                .recommendedSellPrice(2700000)
                .recommendedQuantity(2)
                .expectedProfitGP(400000)
                .expectedProfitPercent(8.0)
                .urgency(SignalUrgency.HIGH)
                .reasoning("Strong upward momentum detected")
                .actionItems(Arrays.asList("Buy 2 x Abyssal whip at 2.5M gp"))
                .validUntil(Instant.now().plusSeconds(3600))
                .build();
        
        // When: Sending buy alert
        alertManager.sendBuyAlert(signal);
        
        // Then: Alert is queued
        assertEquals(1, alertManager.getPendingAlertCount());
        
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
        
        Alert alert = alerts.get(0);
        assertEquals(AlertType.BUY_SIGNAL, alert.getType());
        assertEquals(AlertUrgency.HIGH, alert.getUrgency());
        assertEquals(4151, alert.getItemId());
        assertEquals("Abyssal whip", alert.getItemName());
        assertTrue(alert.getMessage().contains("BUY 2 x Abyssal whip"));
        assertTrue(alert.getMessage().contains("2,500,000 gp"));
    }
    
    @Test
    public void testSendSellAlert_CreatesAlert() {
        // Given: A SELL signal
        TradingSignal signal = TradingSignal.builder()
                .type(SignalType.SELL)
                .itemId(4151)
                .itemName("Abyssal whip")
                .recommendedSellPrice(2700000)
                .recommendedQuantity(2)
                .expectedProfitGP(400000)
                .expectedProfitPercent(8.0)
                .urgency(SignalUrgency.MEDIUM)
                .reasoning("Target price reached")
                .actionItems(Arrays.asList("Sell at 2.7M gp"))
                .validUntil(Instant.now().plusSeconds(3600))
                .build();
        
        // When: Sending sell alert
        alertManager.sendSellAlert(signal);
        
        // Then: Alert is created
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
        assertEquals(AlertType.SELL_SIGNAL, alerts.get(0).getType());
    }
    
    @Test
    public void testSendStopLossAlert_CreatesUrgentAlert() {
        // Given: A position at stop-loss
        FlipPosition position = FlipPosition.builder()
                .itemId(4151)
                .itemName("Abyssal whip")
                .quantity(2)
                .buyPrice(2500000)
                .currentMarketPrice(2300000)
                .stopLossPrice(2325000)
                .stopLossTriggered(true)
                .currentProfitGP(-400000)
                .currentProfitPercent(-8.0)
                .build();
        
        // When: Sending stop-loss alert
        alertManager.sendStopLossAlert(position);
        
        // Then: Critical alert is created
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
        
        Alert alert = alerts.get(0);
        assertEquals(AlertType.STOP_LOSS, alert.getType());
        assertEquals(AlertUrgency.CRITICAL, alert.getUrgency());
        assertTrue(alert.getTitle().contains("STOP-LOSS"));
        assertTrue(alert.getMessage().contains("TRIGGERED"));
        assertTrue(alert.isPlaySound());
    }
    
    @Test
    public void testSendTakeProfitAlert_CreatesHighPriorityAlert() {
        // Given: A position at take-profit
        FlipPosition position = FlipPosition.builder()
                .itemId(4151)
                .itemName("Abyssal whip")
                .quantity(2)
                .buyPrice(2500000)
                .currentMarketPrice(3000000)
                .takeProfitPrice(3000000)
                .takeProfitTriggered(true)
                .currentProfitGP(1000000)
                .currentProfitPercent(20.0)
                .build();
        
        // When: Sending take-profit alert
        alertManager.sendTakeProfitAlert(position);
        
        // Then: High urgency alert is created
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
        
        Alert alert = alerts.get(0);
        assertEquals(AlertType.TAKE_PROFIT, alert.getType());
        assertEquals(AlertUrgency.HIGH, alert.getUrgency());
        assertTrue(alert.getTitle().contains("TAKE-PROFIT"));
        assertTrue(alert.getMessage().contains("TARGET REACHED"));
    }
    
    @Test
    public void testSendExitAlert_CreatesAlert() {
        // Given: A position needing exit
        FlipPosition position = FlipPosition.builder()
                .itemId(4151)
                .itemName("Abyssal whip")
                .quantity(2)
                .buyPrice(2500000)
                .currentMarketPrice(2450000)
                .stopLossTriggered(false)
                .currentProfitGP(-100000)
                .currentProfitPercent(-2.0)
                .build();
        
        // When: Sending exit alert
        alertManager.sendExitAlert(position, "Market reversal detected");
        
        // Then: Alert is created
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
        
        Alert alert = alerts.get(0);
        assertEquals(AlertType.EXIT_SIGNAL, alert.getType());
        assertTrue(alert.getMessage().contains("Market reversal detected"));
    }
    
    @Test
    public void testAlertPriority_CriticalFirst() {
        // Given: Multiple alerts with different urgencies
        alertManager.sendImmediateAlert("Low priority", AlertType.BUY_SIGNAL, AlertUrgency.LOW);
        alertManager.sendImmediateAlert("High priority", AlertType.STOP_LOSS, AlertUrgency.HIGH);
        alertManager.sendImmediateAlert("Critical priority", AlertType.STOP_LOSS, AlertUrgency.CRITICAL);
        alertManager.sendImmediateAlert("Medium priority", AlertType.SELL_SIGNAL, AlertUrgency.MEDIUM);
        
        // When: Processing queue
        List<Alert> alerts = alertManager.processAlertQueue();
        
        // Then: Critical alerts come first
        assertEquals(4, alerts.size());
        assertEquals(AlertUrgency.CRITICAL, alerts.get(0).getUrgency());
        assertEquals(AlertUrgency.HIGH, alerts.get(1).getUrgency());
        assertEquals(AlertUrgency.MEDIUM, alerts.get(2).getUrgency());
        assertEquals(AlertUrgency.LOW, alerts.get(3).getUrgency());
    }
    
    @Test
    public void testDuplicateAlertSuppression() {
        // Given: Same alert sent twice quickly
        TradingSignal signal = TradingSignal.builder()
                .type(SignalType.BUY)
                .itemId(4151)
                .itemName("Abyssal whip")
                .recommendedBuyPrice(2500000)
                .recommendedQuantity(2)
                .expectedProfitGP(400000)
                .expectedProfitPercent(8.0)
                .urgency(SignalUrgency.HIGH)
                .reasoning("Test")
                .actionItems(Collections.emptyList())
                .validUntil(Instant.now().plusSeconds(3600))
                .build();
        
        // When: Sending same alert twice
        alertManager.sendBuyAlert(signal);
        alertManager.sendBuyAlert(signal);
        
        // Then: Only one alert is created (duplicate suppressed)
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
    }
    
    @Test
    public void testAlertHistory() {
        // Given: Multiple alerts sent
        alertManager.sendImmediateAlert("Alert 1", AlertType.BUY_SIGNAL, AlertUrgency.LOW);
        alertManager.sendImmediateAlert("Alert 2", AlertType.SELL_SIGNAL, AlertUrgency.MEDIUM);
        alertManager.sendImmediateAlert("Alert 3", AlertType.EXIT_SIGNAL, AlertUrgency.HIGH);
        
        // Process queue to add to history
        alertManager.processAlertQueue();
        
        // When: Getting history
        List<Alert> history = alertManager.getAlertHistory(10);
        
        // Then: All alerts are in history
        assertEquals(3, history.size());
    }
    
    @Test
    public void testAcknowledgeAlert() {
        // Given: An alert
        alertManager.sendImmediateAlert("Test alert", AlertType.BUY_SIGNAL, AlertUrgency.MEDIUM);
        List<Alert> alerts = alertManager.processAlertQueue();
        Alert alert = alerts.get(0);
        
        // When: Acknowledging alert
        assertFalse(alert.isAcknowledged());
        alertManager.acknowledgeAlert(alert.getId());
        
        // Then: Alert is acknowledged
        assertTrue(alert.isAcknowledged());
        assertNotNull(alert.getAcknowledgedAt());
    }
    
    @Test
    public void testGetUnacknowledgedAlerts() {
        // Given: Multiple alerts, some acknowledged
        alertManager.sendImmediateAlert("Alert 1", AlertType.BUY_SIGNAL, AlertUrgency.LOW);
        alertManager.sendImmediateAlert("Alert 2", AlertType.SELL_SIGNAL, AlertUrgency.MEDIUM);
        alertManager.sendImmediateAlert("Alert 3", AlertType.EXIT_SIGNAL, AlertUrgency.HIGH);
        
        List<Alert> alerts = alertManager.processAlertQueue();
        alertManager.acknowledgeAlert(alerts.get(0).getId());
        
        // When: Getting unacknowledged alerts
        List<Alert> unacknowledged = alertManager.getUnacknowledgedAlerts();
        
        // Then: Only unacknowledged alerts returned
        assertEquals(2, unacknowledged.size());
    }
    
    @Test
    public void testClearAcknowledgedAlerts() {
        // Given: Multiple alerts, some acknowledged
        alertManager.sendImmediateAlert("Alert 1", AlertType.BUY_SIGNAL, AlertUrgency.LOW);
        alertManager.sendImmediateAlert("Alert 2", AlertType.SELL_SIGNAL, AlertUrgency.MEDIUM);
        
        List<Alert> alerts = alertManager.processAlertQueue();
        alertManager.acknowledgeAlert(alerts.get(0).getId());
        
        // When: Clearing acknowledged alerts
        alertManager.clearAcknowledgedAlerts();
        
        // Then: Only unacknowledged remain
        List<Alert> history = alertManager.getAlertHistory(10);
        assertEquals(1, history.size());
    }
    
    @Test
    public void testClearAllAlerts() {
        // Given: Multiple alerts
        alertManager.sendImmediateAlert("Alert 1", AlertType.BUY_SIGNAL, AlertUrgency.LOW);
        alertManager.sendImmediateAlert("Alert 2", AlertType.SELL_SIGNAL, AlertUrgency.MEDIUM);
        
        // When: Clearing all alerts
        alertManager.clearAllAlerts();
        
        // Then: No alerts remain
        assertEquals(0, alertManager.getPendingAlertCount());
        assertEquals(0, alertManager.getAlertHistory(10).size());
    }
    
    @Test
    public void testSendUrgentOpportunityAlert() {
        // Given: An urgent trading signal
        TradingSignal signal = TradingSignal.builder()
                .type(SignalType.BUY)
                .itemId(4151)
                .itemName("Abyssal whip")
                .recommendedBuyPrice(2500000)
                .recommendedQuantity(2)
                .expectedProfitGP(500000)
                .expectedProfitPercent(10.0)
                .urgency(SignalUrgency.IMMEDIATE)
                .reasoning("Flash crash - limited time!")
                .actionItems(Arrays.asList("Act NOW!"))
                .validUntil(Instant.now().plusSeconds(300))
                .build();
        
        // When: Sending urgent opportunity
        alertManager.sendUrgentOpportunityAlert(signal);
        
        // Then: Critical alert is created
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
        
        Alert alert = alerts.get(0);
        assertEquals(AlertUrgency.CRITICAL, alert.getUrgency());
        assertTrue(alert.getTitle().contains("URGENT"));
        assertTrue(alert.getMessage().contains("Time-sensitive"));
    }
    
    @Test
    public void testSendMarketReversalAlert() {
        // Given: A position with market reversal
        FlipPosition position = FlipPosition.builder()
                .itemId(4151)
                .itemName("Abyssal whip")
                .quantity(2)
                .buyPrice(2500000)
                .currentMarketPrice(2600000)
                .currentProfitGP(200000)
                .currentProfitPercent(4.0)
                .build();
        
        // When: Sending reversal alert
        alertManager.sendMarketReversalAlert(position);
        
        // Then: High urgency alert created
        List<Alert> alerts = alertManager.processAlertQueue();
        assertEquals(1, alerts.size());
        
        Alert alert = alerts.get(0);
        assertEquals(AlertType.MARKET_REVERSAL, alert.getType());
        assertEquals(AlertUrgency.HIGH, alert.getUrgency());
        assertTrue(alert.getMessage().contains("reversal detected"));
    }
    
    @Test
    public void testAlertExpiry() {
        // Given: An old alert
        Alert alert = Alert.builder()
                .id(Alert.generateId())
                .type(AlertType.BUY_SIGNAL)
                .urgency(AlertUrgency.LOW)
                .title("Old alert")
                .message("Test")
                .itemId(0)
                .itemName("")
                .recommendedActions(Collections.emptyList())
                .createdAt(Instant.now().minusSeconds(7200)) // 2 hours ago
                .acknowledged(false)
                .playSound(false)
                .soundFile("")
                .autoExecute(false)
                .positionId(0)
                .build();
        
        // Then: Alert is expired
        assertTrue(alert.isExpired());
    }
    
    @Test
    public void testProcessAlertQueue_LimitsTen() {
        // Given: More than 10 unique alerts (using TradingSignals to create truly unique alerts)
        for (int i = 0; i < 15; i++) {
            TradingSignal signal = TradingSignal.builder()
                    .type(SignalType.BUY)
                    .itemId(4151 + i)  // Different item ID for each
                    .itemName("Item " + i)
                    .recommendedBuyPrice(1000000)
                    .recommendedQuantity(1)
                    .expectedProfitGP(100000)
                    .expectedProfitPercent(5.0)
                    .urgency(SignalUrgency.MEDIUM)
                    .reasoning("Test")
                    .actionItems(Collections.emptyList())
                    .validUntil(Instant.now().plusSeconds(3600))
                    .build();
            alertManager.sendBuyAlert(signal);
        }
        
        // When: Processing queue
        List<Alert> alerts = alertManager.processAlertQueue();
        
        // Then: Only 10 alerts returned (due to deduplication, only unique item IDs)
        assertEquals(10, alerts.size());
    }
}

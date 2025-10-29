package com.example.ui;

import com.example.model.Alert;
import com.example.service.AlertManager;
import com.example.service.GEOfferTrackingService;
import com.example.service.PositionManagerService;
import com.example.service.RecommendationEngine;
import com.example.ui.components.ActivePositionsSection;
import com.example.ui.components.AlertsSection;
import com.example.ui.components.CustomScrollBarUI;
import com.example.ui.components.GEOffersSection;
import com.example.ui.components.RecommendationsSection;
import com.example.ui.components.QuickStatsSection;
import com.example.util.ColorScheme;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.PluginPanel;

import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Main panel for the GE Trading Assistant plugin
 * Displays active positions, recommendations, and quick stats
 */
@Slf4j
@Singleton
public class GETradingPanel extends PluginPanel {
    
    private final PositionManagerService positionManager;
    private final RecommendationEngine recommendationEngine;
    private final AlertManager alertManager;
    private final GEOfferTrackingService offerTrackingService;
    
    // UI Sections
    private ActivePositionsSection activePositionsSection;
    private GEOffersSection geOffersSection;
    private RecommendationsSection recommendationsSection;
    private QuickStatsSection quickStatsSection;
    private AlertsSection alertsSection;
    
    // Main container
    private JPanel mainContainer;
    
    @Inject
    public GETradingPanel(
            PositionManagerService positionManager,
            RecommendationEngine recommendationEngine,
            AlertManager alertManager,
            GEOfferTrackingService offerTrackingService) {
        // super() - Use default PluginPanel behavior with scrollpane
        log.info("GETradingPanel constructor called - initializing panel");
        this.positionManager = positionManager;
        this.recommendationEngine = recommendationEngine;
        this.alertManager = alertManager;
        this.offerTrackingService = offerTrackingService;
        
        init();
        
        // Customize the PluginPanel's built-in scrollbar
        customizeScrollbar();
        
        log.info("GETradingPanel initialization complete");
    }
    
    /**
     * Customize the scrollbar provided by PluginPanel
     */
    private void customizeScrollbar() {
        try {
            JScrollPane scrollPane = getScrollPane();
            if (scrollPane != null) {
                JScrollBar verticalBar = scrollPane.getVerticalScrollBar();
                verticalBar.setUI(new CustomScrollBarUI());
                verticalBar.setPreferredSize(new Dimension(8, 0));
                verticalBar.setOpaque(false);
                log.info("Custom scrollbar applied successfully");
            }
        } catch (Exception e) {
            log.error("Failed to customize scrollbar", e);
        }
    }
    
    private void init() {
        log.info("Initializing GETradingPanel UI");
        
        try {
            setLayout(new BorderLayout());
            setBackground(ColorScheme.PANEL_BACKGROUND);
            
            JPanel header = createHeader();
            add(header, BorderLayout.NORTH);
            
            mainContainer = new JPanel();
            mainContainer.setLayout(new BoxLayout(mainContainer, BoxLayout.Y_AXIS));
            mainContainer.setBackground(ColorScheme.PANEL_BACKGROUND);
            mainContainer.setBorder(null); // Remove border
            
            createSections();
            
            // Add mainContainer directly - PluginPanel will wrap it in a scrollpane
            add(mainContainer, BorderLayout.CENTER);
            
            revalidate();
            repaint();
            
            log.info("GETradingPanel initialized successfully");
            
        } catch (Exception e) {
            log.error("=== ERROR IN INIT METHOD ===", e);
            
            JLabel errorLabel = new JLabel("<html><center>ERROR!<br>" + e.getMessage() + "</center></html>");
            errorLabel.setForeground(Color.RED);
            errorLabel.setFont(new Font("Arial", Font.BOLD, 14));
            add(errorLabel, BorderLayout.CENTER);
        }
    }
    
    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ColorScheme.PANEL_BACKGROUND);
        header.setBorder(new EmptyBorder(5, 10, 5, 10));
        
        JLabel titleLabel = new JLabel("GE Trading Assistant");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 16));
        titleLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        header.add(titleLabel, BorderLayout.WEST);
        
        JButton refreshButton = new JButton("Refresh");
        refreshButton.setFocusPainted(false);
        refreshButton.setBackground(ColorScheme.BUTTON_PRIMARY);
        refreshButton.setForeground(ColorScheme.TEXT_PRIMARY);
        refreshButton.setBorder(new EmptyBorder(4, 10, 4, 10));
        refreshButton.setFont(new Font("Arial", Font.PLAIN, 11));
        refreshButton.addActionListener(e -> refresh());
        header.add(refreshButton, BorderLayout.EAST);
        
        return header;
    }
    
    private void createSections() {
        log.debug("Creating panel sections...");
        
        try {
            // Quick Stats Section
            quickStatsSection = new QuickStatsSection(positionManager);
            mainContainer.add(quickStatsSection);
            mainContainer.add(Box.createVerticalStrut(5));
            log.info("Added QuickStatsSection");
            
            // GE Offers Section
            geOffersSection = new GEOffersSection(offerTrackingService);
            mainContainer.add(geOffersSection);
            mainContainer.add(Box.createVerticalStrut(5));
            log.info("Added GEOffersSection");
            
            // Active Positions Section
            activePositionsSection = new ActivePositionsSection(positionManager);
            mainContainer.add(activePositionsSection);
            mainContainer.add(Box.createVerticalStrut(5));
            log.info("Added ActivePositionsSection");
            
            // Trading Recommendations Section
            recommendationsSection = new RecommendationsSection(recommendationEngine);
            mainContainer.add(recommendationsSection);
            mainContainer.add(Box.createVerticalStrut(5));
            log.info("Added RecommendationsSection");
            
            // Alerts Section
            alertsSection = new AlertsSection(alertManager);
            mainContainer.add(alertsSection);
            log.info("Added AlertsSection");
            
            mainContainer.revalidate();
            mainContainer.repaint();
            
            log.info("Panel sections created - Total sections: {}", mainContainer.getComponentCount());
            
        } catch (Exception e) {
            log.error("Error creating panel sections", e);
            
            JLabel errorLabel = new JLabel("<html><center>Error loading panel<br>"
                    + "<span style='font-size:10px;'>" + e.getMessage() + "</span></center></html>");
            errorLabel.setForeground(ColorScheme.CRITICAL);
            errorLabel.setHorizontalAlignment(SwingConstants.CENTER);
            errorLabel.setBorder(new EmptyBorder(20, 10, 20, 10));
            mainContainer.add(errorLabel);
        }
    }
    
    /**
     * Refresh all sections with latest data
     */
    public void refresh() {
        SwingUtilities.invokeLater(() -> {
            try {
                if (quickStatsSection != null) {
                    quickStatsSection.refresh();
                }
                if (geOffersSection != null) {
                    geOffersSection.refresh();
                }
                if (activePositionsSection != null) {
                    activePositionsSection.refresh();
                }
                if (recommendationsSection != null) {
                    recommendationsSection.refresh();
                }
                if (alertsSection != null) {
                    alertsSection.refresh();
                }
                log.debug("Panel refreshed");
            } catch (Exception e) {
                log.error("Error refreshing panel", e);
            }
        });
    }
    
    /**
     * Update a specific position in real-time
     */
    public void updatePosition(int itemId) {
        SwingUtilities.invokeLater(() -> {
            if (activePositionsSection != null) {
                activePositionsSection.updatePosition(itemId);
            }
            if (quickStatsSection != null) {
                quickStatsSection.refresh();
            }
        });
    }
    
    /**
     * Show a new recommendation
     */
    public void addRecommendation() {
        SwingUtilities.invokeLater(() -> {
            if (recommendationsSection != null) {
                recommendationsSection.refresh();
            }
        });
    }
    
    /**
     * Handle alert display
     */
    public void showAlert(String message) {
        SwingUtilities.invokeLater(() -> {
            if (alertsSection != null) {
                alertsSection.refresh();
            }
            log.info("Alert: {}", message);
        });
    }
    
    /**
     * Add a new alert to the alerts section
     */
    public void addAlert(Alert alert) {
        SwingUtilities.invokeLater(() -> {
            if (alertsSection != null) {
                alertsSection.addAlert(alert);
            }
        });
    }
}

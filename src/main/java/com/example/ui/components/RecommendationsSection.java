package com.example.ui.components;

import com.example.model.TradingRecommendation;
import com.example.service.RecommendationEngine;
import com.example.util.ColorScheme;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Section displaying trading recommendations
 */
@Slf4j
public class RecommendationsSection extends JPanel {
    
    private final RecommendationEngine recommendationEngine;
    private final JPanel recommendationsContainer;
    
    public RecommendationsSection(RecommendationEngine recommendationEngine) {
        this.recommendationEngine = recommendationEngine;
        
        setLayout(new BorderLayout());
        setBackground(ColorScheme.PANEL_BACKGROUND);
        setBorder(new EmptyBorder(0, 0, 5, 0));
        
        // Title
        JLabel titleLabel = new JLabel("Recommendations");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 12));
        titleLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        titleLabel.setBorder(new EmptyBorder(5, 5, 5, 5));
        add(titleLabel, BorderLayout.NORTH);
        
        // Recommendations container
        recommendationsContainer = new JPanel();
        recommendationsContainer.setLayout(new BoxLayout(recommendationsContainer, BoxLayout.Y_AXIS));
        recommendationsContainer.setBackground(ColorScheme.PANEL_BACKGROUND);
        recommendationsContainer.setBorder(new EmptyBorder(0, 5, 5, 5));
        
        add(recommendationsContainer, BorderLayout.CENTER);
        
        // Initial load
        refresh();
    }
    
    /**
     * Refresh recommendations
     */
    public void refresh() {
        try {
            List<TradingRecommendation> recommendations = recommendationEngine.generateTopRecommendations(5);
            
            log.debug("Refreshing recommendations - found {} recommendations", recommendations.size());
            
            if (recommendations.isEmpty()) {
                showEmptyState();
                return;
            }
            
            renderRecommendations(recommendations);
            
        } catch (Exception e) {
            log.error("Error refreshing recommendations", e);
            showErrorState();
        }
    }
    
    /**
     * Render recommendations to UI
     */
    private void renderRecommendations(List<TradingRecommendation> recommendations) {
        // Clear old cards
        recommendationsContainer.removeAll();
        
        // Add recommendation cards
        for (TradingRecommendation rec : recommendations) {
            RecommendationCard card = new RecommendationCard(rec);
            recommendationsContainer.add(card);
            recommendationsContainer.add(Box.createVerticalStrut(5));
        }
        
        recommendationsContainer.revalidate();
        recommendationsContainer.repaint();
    }
    
    private void showEmptyState() {
        recommendationsContainer.removeAll();
        
        JLabel emptyLabel = new JLabel("<html><center>"
                + "No recommendations available<br>"
                + "<span style='font-size:10px; color:rgb(128,128,128);'>Analyzing market data...</span>"
                + "</center></html>");
        emptyLabel.setForeground(ColorScheme.TEXT_MUTED);
        emptyLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        emptyLabel.setHorizontalAlignment(SwingConstants.CENTER);
        emptyLabel.setBorder(new EmptyBorder(20, 10, 20, 10));
        
        recommendationsContainer.add(emptyLabel);
        recommendationsContainer.revalidate();
        recommendationsContainer.repaint();
    }
    
    private void showErrorState() {
        recommendationsContainer.removeAll();
        
        JLabel errorLabel = new JLabel("<html><center>"
                + "Error loading recommendations<br>"
                + "<span style='font-size:10px;'>Check logs for details</span>"
                + "</center></html>");
        errorLabel.setForeground(ColorScheme.CRITICAL);
        errorLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        errorLabel.setHorizontalAlignment(SwingConstants.CENTER);
        errorLabel.setBorder(new EmptyBorder(20, 0, 20, 0));
        
        recommendationsContainer.add(errorLabel);
        recommendationsContainer.revalidate();
        recommendationsContainer.repaint();
    }
}

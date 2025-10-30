package com.example.ui.components;

import com.example.model.GEOffer;
import com.example.service.GEOfferTrackingService;
import com.example.util.ColorScheme;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Section displaying active GE offers with quick flip tracking
 */
@Slf4j
public class GEOffersSection extends JPanel {
    
    private final GEOfferTrackingService offerTrackingService;
    private final JPanel offersContainer;
    
    public GEOffersSection(GEOfferTrackingService offerTrackingService) {
        this.offerTrackingService = offerTrackingService;
        
        setLayout(new BorderLayout());
        setBackground(ColorScheme.PANEL_BACKGROUND);
        setBorder(new EmptyBorder(0, 0, 5, 0));
        
        // Title
        JLabel titleLabel = new JLabel("Current GE Offers");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 12));
        titleLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        titleLabel.setBorder(new EmptyBorder(5, 5, 5, 5));
        add(titleLabel, BorderLayout.NORTH);
        
        // Offers container
        offersContainer = new JPanel();
        offersContainer.setLayout(new BoxLayout(offersContainer, BoxLayout.Y_AXIS));
        offersContainer.setBackground(ColorScheme.PANEL_BACKGROUND);
        offersContainer.setBorder(new EmptyBorder(0, 5, 5, 5));
        
        add(offersContainer, BorderLayout.CENTER);
        
        // Initial load
        refresh();
    }
    
    /**
     * Refresh all offers
     */
    public void refresh() {
        try {
            // Use cached offers to avoid client thread requirement
            List<GEOffer> offers = offerTrackingService.getCachedOffers();
            
            if (offers.isEmpty()) {
                showEmptyState();
                return;
            }
            
            // Clear old cards
            offersContainer.removeAll();
            
            // Add offer cards
            for (GEOffer offer : offers) {
                GEOfferCard card = new GEOfferCard(offer, offerTrackingService);
                offersContainer.add(card);
                offersContainer.add(Box.createVerticalStrut(5));
            }
            
            offersContainer.revalidate();
            offersContainer.repaint();
            
        } catch (Exception e) {
            log.error("Error refreshing GE offers", e);
        }
    }
    
    private void showEmptyState() {
        offersContainer.removeAll();
        
        JLabel emptyLabel = new JLabel("No active GE offers");
        emptyLabel.setForeground(ColorScheme.TEXT_MUTED);
        emptyLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        emptyLabel.setHorizontalAlignment(SwingConstants.CENTER);
        emptyLabel.setBorder(new EmptyBorder(20, 0, 20, 0));
        
        offersContainer.add(emptyLabel);
        offersContainer.revalidate();
        offersContainer.repaint();
    }
}

package com.example.ui.components;

import com.example.model.FlipPosition;
import com.example.service.PositionManagerService;
import com.example.util.ColorScheme;
import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Section displaying all active trading positions
 */
@Slf4j
public class ActivePositionsSection extends JPanel {
    
    private final PositionManagerService positionManager;
    private final JPanel positionsContainer;
    private final Map<Integer, PositionCard> positionCards = new HashMap<>();
    
    public ActivePositionsSection(PositionManagerService positionManager) {
        this.positionManager = positionManager;
        
        setLayout(new BorderLayout());
        setBackground(ColorScheme.PANEL_BACKGROUND);
        setBorder(new EmptyBorder(0, 0, 5, 0));
        
        // Title
        JLabel titleLabel = new JLabel("Active Positions");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 12));
        titleLabel.setForeground(ColorScheme.TEXT_PRIMARY);
        titleLabel.setBorder(new EmptyBorder(5, 5, 5, 5));
        add(titleLabel, BorderLayout.NORTH);
        
        // Positions container
        positionsContainer = new JPanel();
        positionsContainer.setLayout(new BoxLayout(positionsContainer, BoxLayout.Y_AXIS));
        positionsContainer.setBackground(ColorScheme.PANEL_BACKGROUND);
        positionsContainer.setBorder(new EmptyBorder(0, 5, 5, 5));
        
        add(positionsContainer, BorderLayout.CENTER);
        
        // Initial load
        refresh();
    }
    
    /**
     * Refresh all positions
     */
    public void refresh() {
        try {
            List<FlipPosition> positions = positionManager.getActivePositions();
            
            if (positions.isEmpty()) {
                showEmptyState();
                return;
            }
            
            // Clear old cards
            positionsContainer.removeAll();
            positionCards.clear();
            
            // Add position cards
            for (FlipPosition position : positions) {
                PositionCard card = new PositionCard(position, positionManager);
                positionCards.put(position.getItemId(), card);
                positionsContainer.add(card);
                positionsContainer.add(Box.createVerticalStrut(5));
            }
            
            positionsContainer.revalidate();
            positionsContainer.repaint();
            
        } catch (Exception e) {
            log.error("Error refreshing active positions", e);
        }
    }
    
    /**
     * Update a specific position
     */
    public void updatePosition(int itemId) {
        PositionCard card = positionCards.get(itemId);
        if (card != null) {
            FlipPosition position = positionManager.getPosition(itemId);
            if (position != null) {
                card.updatePosition(position);
            }
        }
    }
    
    private void showEmptyState() {
        positionsContainer.removeAll();
        positionCards.clear();
        
        JLabel emptyLabel = new JLabel("<html><center>"
                + "No active positions<br>"
                + "<span style='font-size:10px; color:rgb(128,128,128);'>Start trading to see positions here</span>"
                + "</center></html>");
        emptyLabel.setForeground(ColorScheme.TEXT_MUTED);
        emptyLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        emptyLabel.setHorizontalAlignment(SwingConstants.CENTER);
        emptyLabel.setBorder(new EmptyBorder(20, 10, 20, 10));
        
        positionsContainer.add(emptyLabel);
        positionsContainer.revalidate();
        positionsContainer.repaint();
    }
}

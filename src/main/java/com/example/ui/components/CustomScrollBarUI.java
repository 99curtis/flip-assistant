package com.example.ui.components;

import com.example.util.ColorScheme;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

/**
 * Custom scrollbar UI that provides a skinny, dark grey scrollbar
 * matching the plugin's color scheme
 */
public class CustomScrollBarUI extends BasicScrollBarUI {
    
    private static final int SCROLLBAR_WIDTH = 8; // Skinny scrollbar (8px visible)
    private static final int THUMB_INSET = 1; // Minimal inset
    
    @Override
    protected void configureScrollBarColors() {
        this.thumbColor = ColorScheme.SCROLLBAR_THUMB;
        this.thumbDarkShadowColor = ColorScheme.SCROLLBAR_THUMB;
        this.thumbHighlightColor = ColorScheme.SCROLLBAR_THUMB;
        this.thumbLightShadowColor = ColorScheme.SCROLLBAR_THUMB;
        this.trackColor = ColorScheme.SCROLLBAR_TRACK;
        this.trackHighlightColor = ColorScheme.SCROLLBAR_TRACK;
    }
    
    @Override
    protected JButton createDecreaseButton(int orientation) {
        return createZeroButton();
    }
    
    @Override
    protected JButton createIncreaseButton(int orientation) {
        return createZeroButton();
    }
    
    /**
     * Creates an invisible button to hide the default arrow buttons
     */
    private JButton createZeroButton() {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        button.setMinimumSize(new Dimension(0, 0));
        button.setMaximumSize(new Dimension(0, 0));
        return button;
    }
    
    @Override
    public Dimension getPreferredSize(JComponent c) {
        if (scrollbar.getOrientation() == JScrollBar.VERTICAL) {
            return new Dimension(SCROLLBAR_WIDTH, super.getPreferredSize(c).height);
        } else {
            return new Dimension(super.getPreferredSize(c).width, SCROLLBAR_WIDTH);
        }
    }
    
    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        g.setColor(trackColor);
        g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
    }
    
    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }
        
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Calculate thumb dimensions with inset
        int x = thumbBounds.x + THUMB_INSET;
        int y = thumbBounds.y + THUMB_INSET;
        int width = Math.max(1, thumbBounds.width - (THUMB_INSET * 2));
        int height = Math.max(1, thumbBounds.height - (THUMB_INSET * 2));
        
        // Draw rounded thumb
        g2.setColor(thumbColor);
        g2.fillRoundRect(x, y, width, height, 4, 4);
        
        g2.dispose();
    }
    
    @Override
    protected void setThumbBounds(int x, int y, int width, int height) {
        super.setThumbBounds(x, y, width, height);
        scrollbar.repaint();
    }
}

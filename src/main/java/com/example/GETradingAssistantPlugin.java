package com.example;

import com.example.event.GameTickHandler;
import com.example.event.GEOfferHandler;
import com.example.event.PriceUpdateHandler;
import com.example.service.*;
import com.example.ui.GETradingPanel;
import com.example.ui.overlay.GETradingOverlay;
import com.google.inject.Provides;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;

import java.awt.image.BufferedImage;
import java.io.File;

@Slf4j
@PluginDescriptor(
	name = "GE Trading Assistant",
	description = "Active trading assistant that provides real-time signals and manages positions",
	tags = {"ge", "grand exchange", "trading", "flipping", "market"}
)
public class GETradingAssistantPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private GETradingAssistantConfig config;
	
	@Inject
	private ClientToolbar clientToolbar;
	
	@Inject
	private OverlayManager overlayManager;
	
	@Inject
	private EventBus eventBus;
	
	@Inject
	private GETradingPanel panel;
	
	@Inject
	private GETradingOverlay overlay;
	
	// Event Handlers
	@Inject
	private GameTickHandler gameTickHandler;
	
	@Inject
	private PriceUpdateHandler priceUpdateHandler;
	
	@Inject
	private GEOfferHandler geOfferHandler;
	
	// Services
	@Inject
	private PositionManagerService positionManager;
	
	@Inject
	private TradingSignalService signalService;
	
	@Inject
	private RecommendationEngine recommendationEngine;
	
	@Inject
	private AlertManager alertManager;
	
	@Inject
	private DataStorageService storageService;
	
	@Inject
	private GEPriceService priceService;
	
	@Inject
	private GEKeybindService keybindService;
	
	@Inject
	private GEOfferTrackingService offerTrackingService;
	
	private NavigationButton navButton;
	private String currentUsername;

	@Override
	protected void startUp() throws Exception
	{
		log.info("GE Trading Assistant started!");
		
		// Initialize storage service
		try {
			// Get plugin directory from RuneLite
			File pluginDir = new File(System.getProperty("user.home"), ".runelite/ge-trading-assistant");
			storageService.initialize(pluginDir);
			log.info("DataStorageService initialized successfully");
			
			// Set username if already logged in
			updateUsername();
		} catch (Exception e) {
			log.error("Failed to initialize storage service", e);
		}
		
		// Initialize GE Price Service (loads tradeable items from Wiki API)
		try {
			log.info("Initializing GE Price Service...");
			priceService.initialize();
			log.info("GE Price Service initialized successfully");
			
			// Refresh panel after initialization to show data immediately
			SwingUtilities.invokeLater(() -> panel.refresh());
		} catch (Exception e) {
			log.error("Failed to initialize GE Price Service", e);
		}
		
		// Register UI panel (skip icon for now, will use text)
		navButton = NavigationButton.builder()
				.tooltip("GE Trading Assistant")
				.icon(createDefaultIcon())
				.priority(10)
				.panel(panel)
				.build();
		
		clientToolbar.addNavigation(navButton);
		log.info("UI panel registered");
		
		// Register overlay
		overlayManager.add(overlay);
		log.info("Overlay registered");
		
		// Register event handlers
		eventBus.register(gameTickHandler);
		eventBus.register(priceUpdateHandler);
		eventBus.register(geOfferHandler);
		eventBus.register(keybindService);
		log.info("Event handlers registered");
		
		// Start keybind service
		keybindService.startUp();
		log.info("Keybind service started");
	}

	@Override
	protected void shutDown() throws Exception
	{
		log.info("GE Trading Assistant stopped!");
		
		// Remove UI panel
		if (navButton != null) {
			clientToolbar.removeNavigation(navButton);
			navButton = null;
		}
		
		// Remove overlay
		overlayManager.remove(overlay);
		
		// Unregister event handlers
		eventBus.unregister(gameTickHandler);
		eventBus.unregister(priceUpdateHandler);
		eventBus.unregister(geOfferHandler);
		eventBus.unregister(keybindService);
		
		// Stop keybind service
		keybindService.shutDown();
		
		// Save and cleanup storage
		try {
			storageService.close();
		} catch (Exception e) {
			log.error("Error closing storage service", e);
		}
	}
	
	/**
	 * Create a simple default icon
	 */
	private BufferedImage createDefaultIcon() {
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = image.createGraphics();
		
		// Draw a simple GE icon (green circle with dollar sign)
		g.setColor(new java.awt.Color(46, 204, 113));
		g.fillOval(2, 2, 12, 12);
		
		g.setColor(java.awt.Color.WHITE);
		g.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 10));
		g.drawString("$", 5, 12);
		
		g.dispose();
		return image;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged gameStateChanged)
	{
		if (gameStateChanged.getGameState() == GameState.LOGGED_IN)
		{
			// Update username and load data for this user
			updateUsername();
			
			client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", 
					"GE Trading Assistant is active! Check the sidebar panel.", null);
			
			// Update GE offers cache with any pre-existing offers
			try {
				offerTrackingService.getCurrentOffers();
				log.info("Updated cache with pre-existing GE offers");
			} catch (Exception e) {
				log.error("Error updating GE offers cache", e);
			}
			
			// Refresh panel when logged in
			panel.refresh();
			
			// Log active services status
			log.info("Active positions: {}", positionManager.getActivePositions().size());
			log.info("Pending alerts: {}", alertManager.getPendingAlertCount());
			
			// Check if user wants notifications enabled
			if (config.enableTrayNotifications()) {
				log.info("Tray notifications are enabled");
			}
			
			// Services are injected and used by the UI panel and event handlers
			log.debug("TradingSignalService initialized: {}", signalService != null);
			log.debug("RecommendationEngine initialized: {}", recommendationEngine != null);
		}
		else if (gameStateChanged.getGameState() == GameState.LOGIN_SCREEN || 
		         gameStateChanged.getGameState() == GameState.LOGGING_IN)
		{
			// Save data when logging out
			storageService.save();
		}
	}
	
	/**
	 * Update the current username and load their data
	 */
	private void updateUsername() {
		try {
			if (client.getLocalPlayer() != null) {
				String username = client.getLocalPlayer().getName();
				if (username != null && !username.isEmpty() && !username.equals(currentUsername)) {
					currentUsername = username;
					storageService.setUsername(username);
					log.info("Username set to: {}", username);
					
					// Refresh UI to show loaded data
					panel.refresh();
				}
			}
		} catch (Exception e) {
			log.error("Failed to update username", e);
		}
	}

	@Provides
	GETradingAssistantConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(GETradingAssistantConfig.class);
	}
}

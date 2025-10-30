package com.example;

import com.example.model.enums.RiskProfile;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;

@ConfigGroup("getradingassistant")
public interface GETradingAssistantConfig extends Config
{
	@ConfigSection(
		name = "Trading Settings",
		description = "Core trading configuration",
		position = 0
	)
	String tradingSection = "trading";

	@ConfigSection(
		name = "Risk Management",
		description = "Capital and risk management settings",
		position = 1
	)
	String riskSection = "risk";

	@ConfigSection(
		name = "Alert Settings",
		description = "Notification and alert preferences",
		position = 2
	)
	String alertSection = "alerts";

	@ConfigSection(
		name = "Quick Flip Settings",
		description = "Settings for quick flip offers",
		position = 3
	)
	String quickFlipSection = "quickFlip";

	@ConfigSection(
		name = "GE Keybinds",
		description = "Keybinds for auto-filling GE offer prices",
		position = 4
	)
	String keybindSection = "keybinds";

	// Trading Settings
	@ConfigItem(
		keyName = "minimumProfitPercent",
		name = "Minimum Profit %",
		description = "Minimum profit percentage to consider for trading signals",
		section = tradingSection,
		position = 1
	)
	default int minimumProfitPercent()
	{
		return 5;
	}

	@ConfigItem(
		keyName = "minimumExpectedProfit",
		name = "Minimum Expected Profit (GP)",
		description = "Minimum expected profit in GP to display recommendations (helps filter low-profit flips)",
		section = tradingSection,
		position = 2
	)
	default int minimumExpectedProfit()
	{
		return 100000;
	}

	@ConfigItem(
		keyName = "minimumConfidence",
		name = "Minimum Confidence",
		description = "Minimum confidence score (0-100) for trading signals",
		section = tradingSection,
		position = 3
	)
	default int minimumConfidence()
	{
		return 60;
	}

	@ConfigItem(
		keyName = "autoRefreshSignals",
		name = "Auto-refresh Signals",
		description = "Automatically refresh trading signals periodically",
		section = tradingSection,
		position = 4
	)
	default boolean autoRefreshSignals()
	{
		return true;
	}

	// Risk Management
	@ConfigItem(
		keyName = "riskProfile",
		name = "Risk Profile",
		description = "Your risk tolerance level (affects position sizing and limits)",
		section = riskSection,
		position = 1
	)
	default RiskProfile riskProfile()
	{
		return RiskProfile.MODERATE;
	}

	@ConfigItem(
		keyName = "startingCapital",
		name = "Starting Capital (GP)",
		description = "Your starting capital in GP for position sizing calculations",
		section = riskSection,
		position = 2
	)
	default int startingCapital()
	{
		return 10000000;
	}

	@ConfigItem(
		keyName = "maxCapitalPerTrade",
		name = "Max Capital Per Trade (%)",
		description = "Maximum percentage of capital to allocate to a single trade (1-100)",
		section = riskSection,
		position = 3
	)
	default int maxCapitalPerTrade()
	{
		return 20;
	}

	@ConfigItem(
		keyName = "enableCapitalManagement",
		name = "Enable Capital Management",
		description = "Enable capital allocation and risk management features",
		section = riskSection,
		position = 4
	)
	default boolean enableCapitalManagement()
	{
		return true;
	}

	@ConfigItem(
		keyName = "enableTrailingStops",
		name = "Enable Trailing Stops",
		description = "Automatically adjust stop-loss as positions become profitable",
		section = riskSection,
		position = 5
	)
	default boolean enableTrailingStops()
	{
		return true;
	}

	// Alert Settings
	@ConfigItem(
		keyName = "enableTrayNotifications",
		name = "Enable Notifications",
		description = "Show system tray notifications for important alerts",
		section = alertSection,
		position = 1
	)
	default boolean enableTrayNotifications()
	{
		return true;
	}

	@ConfigItem(
		keyName = "enableCriticalAlerts",
		name = "Critical Alerts",
		description = "Show alerts for stop-loss hits and critical price changes",
		section = alertSection,
		position = 2
	)
	default boolean enableCriticalAlerts()
	{
		return true;
	}

	@ConfigItem(
		keyName = "enableProfitAlerts",
		name = "Profit Target Alerts",
		description = "Show alerts when profit targets are reached",
		section = alertSection,
		position = 3
	)
	default boolean enableProfitAlerts()
	{
		return true;
	}

	@ConfigItem(
		keyName = "enableSignalAlerts",
		name = "New Signal Alerts",
		description = "Show alerts for new high-confidence trading signals",
		section = alertSection,
		position = 4
	)
	default boolean enableSignalAlerts()
	{
		return false;
	}

	@ConfigItem(
		keyName = "minimumAlertConfidence",
		name = "Minimum Alert Confidence",
		description = "Minimum confidence score to trigger signal alerts (0-100)",
		section = alertSection,
		position = 5
	)
	default int minimumAlertConfidence()
	{
		return 75;
	}

	// Quick Flip Settings
	@ConfigItem(
		keyName = "quickFlipMode",
		name = "Quick Flip Mode",
		description = "Enable quick flip tracking for faster offer adjustments",
		section = quickFlipSection,
		position = 1
	)
	default boolean quickFlipMode()
	{
		return true;
	}

	@ConfigItem(
		keyName = "quickFlipStaleMinutes",
		name = "Offer Stale Time (minutes)",
		description = "Minutes before suggesting offer adjustment in quick flip mode",
		section = quickFlipSection,
		position = 2
	)
	default int quickFlipStaleMinutes()
	{
		return 2;
	}

	@ConfigItem(
		keyName = "showGEOffersSection",
		name = "Show GE Offers Section",
		description = "Display current GE offers with timing and adjustment suggestions",
		section = quickFlipSection,
		position = 3
	)
	default boolean showGEOffersSection()
	{
		return true;
	}

	@ConfigItem(
		keyName = "autoRefreshOffers",
		name = "Auto-refresh Offers",
		description = "Automatically refresh GE offers display every tick",
		section = quickFlipSection,
		position = 4
	)
	default boolean autoRefreshOffers()
	{
		return true;
	}

	// GE Keybind Settings
	@ConfigItem(
		keyName = "fillBuyPriceKeybind",
		name = "Fill Buy Price Keybind",
		description = "Keybind to auto-fill buy price (instant sell price + offset)",
		section = keybindSection,
		position = 1
	)
	default Keybind fillBuyPriceKeybind()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "fillSellPriceKeybind",
		name = "Fill Sell Price Keybind",
		description = "Keybind to auto-fill sell price (instant buy price - offset)",
		section = keybindSection,
		position = 2
	)
	default Keybind fillSellPriceKeybind()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "buyPriceOffset",
		name = "Buy Price Offset",
		description = "Amount to add to instant sell price when auto-filling buy offers (can be negative)",
		section = keybindSection,
		position = 3
	)
	default int buyPriceOffset()
	{
		return 1;
	}

	@ConfigItem(
		keyName = "sellPriceOffset",
		name = "Sell Price Offset",
		description = "Amount to subtract from instant buy price when auto-filling sell offers (can be negative)",
		section = keybindSection,
		position = 4
	)
	default int sellPriceOffset()
	{
		return 1;
	}

	@ConfigItem(
		keyName = "enableKeybinds",
		name = "Enable GE Keybinds",
		description = "Enable keybinds for auto-filling GE offer prices",
		section = keybindSection,
		position = 5
	)
	default boolean enableKeybinds()
	{
		return true;
	}
}

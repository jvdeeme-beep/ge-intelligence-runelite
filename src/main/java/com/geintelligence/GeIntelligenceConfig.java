package com.geintelligence;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Notification;

@ConfigGroup(GeIntelligenceConfig.GROUP)
public interface GeIntelligenceConfig extends Config
{
	String GROUP = "geintelligence";
	String CONNECT = "connect";
	String LINK_CODE = "linkCode";
	String TOKEN = "token";

	@ConfigItem(
		keyName = CONNECT,
		name = "Connect to GE Intelligence",
		description = "Sends your Grand Exchange offers (item, amount, price and progress) to your own GE Intelligence account",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers. It also sends your Grand Exchange offers: item, amount, price and progress",
		position = 1
	)
	default boolean connect()
	{
		return false;
	}

	@ConfigItem(
		keyName = LINK_CODE,
		name = "Link code",
		description = "Get a code on your account page at ge-intelligence.vercel.app and paste it here. It disappears once it worked",
		position = 2
	)
	default String linkCode()
	{
		return "";
	}

	@ConfigItem(
		keyName = "followAll",
		name = "Follow every buy offer",
		description = "On: also follow items that GE Intelligence did not recommend. Off: buying food for yourself does not show up as a flip",
		position = 3
	)
	default boolean followAll()
	{
		return false;
	}

	@ConfigItem(
		keyName = "chatMessages",
		name = "Messages in the chat box",
		description = "Shows a message in the game when an offer is followed, bought or sold",
		position = 4
	)
	default boolean chatMessages()
	{
		return true;
	}

	@ConfigItem(
		keyName = "priceAlerts",
		name = "Price alerts",
		description = "Tells you when the price of a running flip crashes, or when you need to change your price",
		position = 5
	)
	default Notification priceAlerts()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "showPrice",
		name = "Show the price",
		description = "Shows what to buy or sell for above the Grand Exchange when you make an offer for a flip",
		position = 6
	)
	default boolean showPrice()
	{
		return true;
	}

	/** The key of this plugin for your GE Intelligence account. It has nothing to do with your RuneScape login. */
	@ConfigItem(
		keyName = TOKEN,
		name = "",
		description = "",
		hidden = true,
		secret = true
	)
	default String token()
	{
		return "";
	}
}

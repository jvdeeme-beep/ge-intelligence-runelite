package com.geintelligence;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Shows the price of your flip above the Grand Exchange while you make an offer. You type it yourself. */
class PriceOverlay extends Overlay
{
	private static final int NOTHING = -1;
	private static final int PADDING = 7;
	private static final int GAP = 4;
	private static final Color BACKGROUND = new Color(30, 30, 30, 235);

	private final Client client;
	private final GeIntelligenceConfig config;

	private volatile List<Ask> asks = Collections.emptyList();
	private volatile int bidItem = NOTHING;
	private volatile Bid bid;

	@Inject
	PriceOverlay(Client client, GeIntelligenceConfig config)
	{
		this.client = client;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	void setAsks(List<Ask> asks)
	{
		this.asks = asks;
	}

	/** @param bid null when we do not recommend this item now */
	void setBid(int item, Bid bid)
	{
		this.bid = bid;
		bidItem = item;
	}

	/** The item in the buy offer that the player is making, or -1. */
	int buying()
	{
		return isOpen() && client.getVarbitValue(VarbitID.GE_NEWOFFER_TYPE) == 0 ? client.getVarpValue(VarPlayerID.TRADINGPOST_SEARCH) : NOTHING;
	}

	private boolean isOpen()
	{
		final Widget setup = client.getWidget(InterfaceID.GeOffers.SETUP);
		return setup != null && !setup.isHidden();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showPrice() || !isOpen())
		{
			return null;
		}
		final Widget window = client.getWidget(InterfaceID.GeOffers.CONTENTS);
		if (window == null)
		{
			return null;
		}
		final int item = client.getVarpValue(VarPlayerID.TRADINGPOST_SEARCH);
		if (client.getVarbitValue(VarbitID.GE_NEWOFFER_TYPE) == 0)
		{
			final Bid b = bid;
			if (b != null && item == bidItem)
			{
				draw(graphics, window.getBounds(), String.format(Locale.US, "Buy %,d for %,d each", b.qty, b.price),
					String.format(Locale.US, "Then sell for %,d each, %s GP after tax", b.sell, signed(b.profit)));
			}
			return null;
		}
		final Ask ask = find(item);
		if (ask != null)
		{
			draw(graphics, window.getBounds(), String.format(Locale.US, "Sell for %,d each", ask.price),
				String.format(Locale.US, "%,d from your flip, %s GP after tax", ask.qty, signed(ask.profit)));
		}
		return null;
	}

	private static String signed(long n)
	{
		return String.format(Locale.US, "%s%,d", n > 0 ? "+" : "", n);
	}

	private Ask find(int item)
	{
		for (Ask ask : asks)
		{
			if (ask.item == item)
			{
				return ask;
			}
		}
		return null;
	}

	private static void draw(Graphics2D graphics, Rectangle window, String price, String profit)
	{
		final Font big = FontManager.getRunescapeBoldFont();
		final Font small = FontManager.getRunescapeSmallFont();
		final int bigHeight = graphics.getFontMetrics(big).getHeight();
		final int smallHeight = graphics.getFontMetrics(small).getHeight();
		final int width = 2 * PADDING + Math.max(graphics.getFontMetrics(big).stringWidth(price), graphics.getFontMetrics(small).stringWidth(profit));
		final int height = 2 * PADDING + bigHeight + smallHeight;
		final int x = window.x + (window.width - width) / 2;
		// Above the window, or over its title when there is no room
		final int y = Math.max(0, window.y - height - GAP);

		graphics.setColor(BACKGROUND);
		graphics.fillRect(x, y, width, height);
		graphics.setColor(ColorScheme.GRAND_EXCHANGE_ALCH);
		graphics.setStroke(new BasicStroke(1));
		graphics.drawRect(x, y, width - 1, height - 1);
		graphics.setFont(big);
		graphics.drawString(price, x + (width - graphics.getFontMetrics(big).stringWidth(price)) / 2, y + PADDING + graphics.getFontMetrics(big).getAscent());
		graphics.setFont(small);
		graphics.setColor(Color.WHITE);
		graphics.drawString(profit, x + (width - graphics.getFontMetrics(small).stringWidth(profit)) / 2, y + PADDING + bigHeight + graphics.getFontMetrics(small).getAscent());
	}
}

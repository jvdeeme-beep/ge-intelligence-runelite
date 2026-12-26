package com.geintelligence;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.AsyncBufferedImage;

/** One slot in the side panel, drawn like in the Grand Exchange. */
class SlotBox extends JComponent
{
	private static final int HEIGHT = 58;
	private static final int BAR = 2;
	private static final int EDGE = 4;
	private static final Color EMPTY = new Color(0x211b3b);
	private static final Color EMPTY_INK = new Color(0x7d74a3);

	private final Slot slot;
	private final Color color;
	private final boolean selected;
	private final AsyncBufferedImage image;

	/** @param slot null when it is free */
	SlotBox(Slot slot, boolean needsYou, boolean selected, ItemManager itemManager, Runnable click)
	{
		this.slot = slot;
		this.selected = selected;
		color = slot == null ? Style.LINE : needsYou ? Style.LOSS : slot.buying ? Style.GOLD : Style.GOOD;
		image = slot == null ? null : itemManager.getImage(slot.item);
		setPreferredSize(new Dimension(0, HEIGHT));
		if (slot == null)
		{
			return;
		}
		image.onLoaded(this::repaint);
		setToolTipText(slot.name + ": " + Style.number(slot.done) + " of " + Style.number(slot.total));
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				click.run();
			}
		});
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		final int width = getWidth();
		final int height = getHeight();
		graphics.setColor(slot == null ? EMPTY : selected ? Style.LINE : Style.CARD);
		graphics.fillRect(0, 0, width, height);
		graphics.setColor(color);
		graphics.drawRect(0, 0, width - 1, height - 1);
		final Font font = FontManager.getRunescapeSmallFont();
		if (slot == null)
		{
			center(graphics, font, "Empty", height / 2 + 5, EMPTY_INK);
			return;
		}
		if (selected)
		{
			graphics.drawRect(1, 1, width - 3, height - 3);
		}
		center(graphics, font, slot.buying ? "Buy" : "Sell", 14, color);
		graphics.drawImage(image, (width - image.getWidth()) / 2, 10, null);
		center(graphics, font, slot.progress(), height - 8, Style.INK);
		graphics.setColor(Style.LINE.darker());
		graphics.fillRect(EDGE, height - 6, width - 2 * EDGE, BAR);
		graphics.setColor(color);
		graphics.fillRect(EDGE, height - 6, (int) Math.round((width - 2 * EDGE) * Math.min(1, slot.part())), BAR);
	}

	/** With a dark edge, so it stays readable on top of the picture. */
	private void center(Graphics graphics, Font font, String text, int y, Color ink)
	{
		final FontMetrics size = graphics.getFontMetrics(font);
		final int x = (getWidth() - size.stringWidth(text)) / 2;
		graphics.setFont(font);
		graphics.setColor(Color.BLACK);
		graphics.drawString(text, x + 1, y + 1);
		graphics.setColor(ink);
		graphics.drawString(text, x, y);
	}
}

package com.geintelligence;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import net.runelite.client.ui.FontManager;

/** The colours of the site and the pieces that the side panel is made of. */
final class Style
{
	static final Color NIGHT = new Color(0x1a1630);
	static final Color CARD = new Color(0x261f44);
	static final Color LINE = new Color(0x3a3160);
	static final Color INK = new Color(0xf1ecff);
	static final Color QUIET = new Color(0xa79fc6);
	static final Color GOLD = new Color(0xf2b75c);
	static final Color GOOD = new Color(0x7fdc9a);
	private static final Color GOOD_QUIET = new Color(0x4f8f6b);
	static final Color LOSS = new Color(0xf39a88);

	private static final int WEEK_HEIGHT = 34;

	private Style()
	{
	}

	/** A column: everything under each other, as wide as it can be. */
	static JPanel column(Color background)
	{
		final JPanel panel = new JPanel(new GridBagLayout());
		panel.setBackground(background);
		return panel;
	}

	static void put(JPanel column, Component piece, int gap)
	{
		final GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = column.getComponentCount();
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(gap, 0, 0, 0);
		column.add(piece, c);
	}

	static JLabel label(String text, Color color, Font font)
	{
		final JLabel label = new JLabel();
		// Names come from the internet: they are never read as HTML
		label.putClientProperty("html.disable", Boolean.TRUE);
		label.setText(text);
		label.setForeground(color);
		label.setFont(font);
		return label;
	}

	static JLabel small(String text, Color color)
	{
		return label(text, color, FontManager.getRunescapeSmallFont());
	}

	static JLabel bold(String text, Color color)
	{
		return label(text, color, FontManager.getRunescapeBoldFont());
	}

	/** Text that goes on to the next line when it does not fit. */
	static JTextArea text(String text, Color color, Font font, int width)
	{
		final JTextArea area = new JTextArea(text);
		area.setFont(font);
		area.setForeground(color);
		area.setOpaque(false);
		area.setEditable(false);
		area.setFocusable(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setBorder(null);
		area.setSize(width, Short.MAX_VALUE);
		area.setPreferredSize(new Dimension(width, area.getPreferredSize().height));
		return area;
	}

	/** The one button that matters. */
	static JButton goldButton(String text, Runnable action)
	{
		final JButton button = new JButton(text)
		{
			@Override
			protected void paintComponent(Graphics graphics)
			{
				graphics.setColor(getModel().isRollover() ? GOLD.brighter() : GOLD);
				graphics.fillRect(0, 0, getWidth(), getHeight());
				((Graphics2D) graphics).setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
				final FontMetrics size = graphics.getFontMetrics(getFont());
				graphics.setFont(getFont());
				graphics.setColor(NIGHT);
				graphics.drawString(getText(), (getWidth() - size.stringWidth(getText())) / 2, (getHeight() - size.getHeight()) / 2 + size.getAscent());
			}
		};
		button.setFont(FontManager.getRunescapeBoldFont());
		button.setPreferredSize(new Dimension(0, 28));
		return plain(button, action);
	}

	/** A quiet button that looks like a link. */
	static JButton link(String text, Color color, Runnable action)
	{
		final JButton button = new JButton(text);
		button.setFont(FontManager.getRunescapeSmallFont());
		button.setForeground(color);
		button.setMargin(new Insets(0, 0, 0, 0));
		plain(button, action);
		button.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
		return button;
	}

	private static JButton plain(JButton button, Runnable action)
	{
		button.setBorderPainted(true);
		button.setBorder(null);
		button.setContentAreaFilled(false);
		button.setOpaque(false);
		button.setFocusPainted(false);
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.addActionListener((e) -> action.run());
		return button;
	}

	/** One small bar for each day, today brighter than the others. */
	static JPanel week(long[] days)
	{
		long most = 1;
		for (long day : days)
		{
			most = Math.max(most, Math.abs(day));
		}
		final JPanel week = new JPanel(new GridLayout(1, 0, 4, 0));
		week.setOpaque(false);
		for (int i = 0; i < days.length; i++)
		{
			final boolean today = i == days.length - 1;
			final LocalDate date = LocalDate.now().minusDays(days.length - 1L - i);
			final double part = (double) Math.abs(days[i]) / most;
			final Color color = days[i] == 0 ? LINE : days[i] < 0 ? LOSS : today ? GOOD : GOOD_QUIET;
			final String letter = date.getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.ENGLISH);
			final JComponent day = new JComponent()
			{
				@Override
				protected void paintComponent(Graphics graphics)
				{
					final int height = (int) Math.max(2, Math.round(WEEK_HEIGHT * part));
					graphics.setColor(color);
					graphics.fillRect(0, WEEK_HEIGHT - height, getWidth(), height);
					graphics.setFont(FontManager.getRunescapeSmallFont());
					graphics.setColor(today ? INK : QUIET);
					graphics.drawString(letter, (getWidth() - graphics.getFontMetrics().stringWidth(letter)) / 2, WEEK_HEIGHT + 14);
				}
			};
			day.setPreferredSize(new Dimension(0, WEEK_HEIGHT + 16));
			day.setToolTipText((today ? "Today" : date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH))) + ": " + signed(days[i]) + " GP");
			week.add(day);
		}
		return week;
	}

	/** @param part from 0 to 1 */
	static JComponent bar(double part, Color color)
	{
		final JComponent bar = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics graphics)
			{
				graphics.setColor(LINE);
				graphics.fillRect(0, 0, getWidth(), getHeight());
				graphics.setColor(color);
				graphics.fillRect(0, 0, (int) Math.round(getWidth() * Math.max(0, Math.min(1, part))), getHeight());
			}
		};
		bar.setPreferredSize(new Dimension(0, 3));
		bar.setMinimumSize(new Dimension(0, 3));
		return bar;
	}

	static String number(long n)
	{
		return String.format(Locale.US, "%,d", n);
	}

	static String signed(long n)
	{
		return (n > 0 ? "+" : "") + number(n);
	}

	/** Like 12m, 2h or 3d. */
	static String since(long then)
	{
		final long minutes = Math.max(0, (System.currentTimeMillis() - then) / 60_000);
		if (minutes < 60)
		{
			return Math.max(1, minutes) + "m";
		}
		return minutes < 24 * 60 ? minutes / 60 + "h" : minutes / (24 * 60) + "d";
	}
}

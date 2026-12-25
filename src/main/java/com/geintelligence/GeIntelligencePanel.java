package com.geintelligence;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Locale;
import java.util.function.BiConsumer;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.LinkBrowser;

/** The side panel. It only shows things: the player places every offer himself. */
class GeIntelligencePanel extends PluginPanel
{
	private static final int CARD_PADDING = 8;
	private static final int STRIPE = 3;
	private static final int BAR_HEIGHT = 5;
	private static final int WIDTH = PANEL_WIDTH - 2 * BORDER_OFFSET;
	private static final Color GOLD = ColorScheme.GRAND_EXCHANGE_ALCH;
	private static final Color GOOD = ColorScheme.GRAND_EXCHANGE_PRICE;
	private static final Color LOSS = new Color(255, 120, 110);
	private static final Color QUIET = ColorScheme.LIGHT_GRAY_COLOR;

	private final ItemManager itemManager;

	private Runnable refresh = () -> { };
	private BiConsumer<String, String> close = (id, how) -> { };

	@Inject
	GeIntelligencePanel(ItemManager itemManager)
	{
		this.itemManager = itemManager;
	}

	/** @param close tells how a flip ended that we could not see */
	void setActions(Runnable refresh, BiConsumer<String, String> close)
	{
		this.refresh = refresh;
		this.close = close;
	}

	@Override
	public void onActivate()
	{
		refresh.run();
	}

	void showSetup(boolean connected)
	{
		removeAll();
		add(title("GE Intelligence"));
		final JPanel card = card(null);
		put(card, text("Follow your flips while you play. Link your free account to start.", Color.WHITE));
		put(card, text("1. Click the button below and get a link code.", QUIET));
		put(card, text("2. Open the settings of this plugin (the wrench, then search for GE Intelligence)"
			+ (connected ? "." : " and turn on Connect to GE Intelligence."), QUIET));
		put(card, text("3. Paste the code in Link code.", QUIET));
		put(card, button("Get a link code", () -> LinkBrowser.browse(GeIntelligenceApi.SITE + "/account?runelite")));
		add(card);
		addLinks();
		redraw();
	}

	void showLoading()
	{
		showNote("Loading your flips...", false);
	}

	void showProblem()
	{
		showNote("We cannot reach GE Intelligence right now. We try again by ourselves.", true);
	}

	private void addLinks()
	{
		add(button("Find flips on the site", () -> LinkBrowser.browse(GeIntelligenceApi.SITE)));
		add(button("Join our Discord", () -> LinkBrowser.browse(GeIntelligenceApi.SITE + "/discord")));
	}

	private void showNote(String note, boolean retry)
	{
		removeAll();
		add(title("GE Intelligence"));
		final JPanel card = card(null);
		put(card, text(note, QUIET));
		if (retry)
		{
			put(card, button("Try again", refresh));
		}
		add(card);
		redraw();
	}

	void showOverview(Overview o)
	{
		removeAll();

		if (o.today != null)
		{
			final JPanel today = card(null);
			put(today, row("Profit today", QUIET, signed(o.today.profit) + " GP", o.today.profit < 0 ? LOSS : GOOD));
			put(today, text(o.today.flips == 0 ? "No flips finished yet" : o.today.flips == 1 ? "1 flip finished, after tax"
				: o.today.flips + " flips finished, after tax", QUIET));
			add(today);
		}

		final int count = o.running == null ? 0 : o.running.size();
		add(title(count == 0 ? "Running flips" : "Running flips (" + count + ")"));
		if (count == 0)
		{
			final JPanel empty = card(null);
			put(empty, text("Pick one from Find flips on the site and place the buy offer in the game. It shows up here by itself.", QUIET));
			add(empty);
		}
		else
		{
			o.running.forEach((f) -> add(flipCard(f)));
		}

		addLinks();
		redraw();
	}

	private JPanel flipCard(Overview.Flip f)
	{
		final boolean buying = "buying".equals(f.stage);
		final boolean todo = f.advice != null || !f.placed || f.gone;
		final JPanel card = card(todo ? GOLD : null);
		put(card, item(f.item, f.name));
		if (f.gone)
		{
			put(card, text("This offer is not in your Grand Exchange.", GOLD));
			put(card, text("We missed how it ended. Tell us, so your list is right again.", QUIET));
		}
		else if (f.advice != null)
		{
			put(card, text(f.advice.title, GOLD));
			put(card, text(f.advice.text, QUIET));
		}
		else if (!f.placed)
		{
			put(card, text("Bought. Now place a sell offer.", GOLD));
		}
		if (f.progress != null && f.progress.total > 0)
		{
			put(card, row(buying ? "Bought" : "Sold", QUIET, number(f.progress.done) + " of " + number(f.progress.total), Color.WHITE));
			put(card, bar((double) f.progress.done / f.progress.total));
		}
		else
		{
			put(card, row(f.placed ? "Amount" : "To sell", QUIET, number(f.qty), Color.WHITE));
		}
		put(card, row(buying ? "Buy for" : "Bought for", QUIET, number(f.buy) + " each", Color.WHITE));
		put(card, row("Sell for", QUIET, number(f.sell) + " each", f.placed ? Color.WHITE : GOLD));
		put(card, row("Profit after tax", QUIET, signed(f.profit) + " GP", f.profit < 0 ? LOSS : GOOD));
		if (f.gone)
		{
			put(card, button("I bought them all", () -> close.accept(f.id, "bought")));
		}
		else if (!f.placed)
		{
			put(card, button("I already sold them", () -> close.accept(f.id, "sold")));
		}
		if (f.gone || !f.placed)
		{
			put(card, button("Remove from my list", () -> close.accept(f.id, "remove")));
		}
		return card;
	}

	// ---- The pieces

	/** @param stripe the colour on the left, or null */
	private static JPanel card(Color stripe)
	{
		final JPanel card = new JPanel(new GridBagLayout());
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, STRIPE, 0, 0, stripe == null ? ColorScheme.DARKER_GRAY_COLOR : stripe),
			BorderFactory.createEmptyBorder(CARD_PADDING, CARD_PADDING, CARD_PADDING, CARD_PADDING)));
		return card;
	}

	private static void put(JPanel card, JComponent piece)
	{
		final GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = card.getComponentCount();
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(c.gridy == 0 ? 0 : 4, 0, 0, 0);
		card.add(piece, c);
	}

	private static JLabel title(String text)
	{
		final JLabel label = label(text, Color.WHITE, FontManager.getRunescapeBoldFont());
		label.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
		return label;
	}

	private JPanel item(int id, String name)
	{
		final JPanel line = new JPanel(new BorderLayout(6, 0));
		line.setOpaque(false);
		final JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		itemManager.getImage(id).addTo(icon);
		line.add(icon, BorderLayout.WEST);
		final JLabel label = label(name, Color.WHITE, FontManager.getRunescapeBoldFont());
		label.setToolTipText(name);
		line.add(label, BorderLayout.CENTER);
		return line;
	}

	private static JPanel row(String left, Color leftColor, String right, Color rightColor)
	{
		final JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.add(label(left, leftColor, FontManager.getRunescapeSmallFont()), BorderLayout.WEST);
		final JLabel value = label(right, rightColor, FontManager.getRunescapeSmallFont());
		value.setHorizontalAlignment(JLabel.RIGHT);
		row.add(value, BorderLayout.CENTER);
		return row;
	}

	private static JLabel label(String text, Color color, Font font)
	{
		final JLabel label = new JLabel();
		// Names come from the internet: they are never read as HTML
		label.putClientProperty("html.disable", Boolean.TRUE);
		label.setText(text);
		label.setForeground(color);
		label.setFont(font);
		return label;
	}

	/** Text that goes on to the next line when it does not fit. */
	private static JTextArea text(String text, Color color)
	{
		final JTextArea area = new JTextArea(text);
		area.setFont(FontManager.getRunescapeSmallFont());
		area.setForeground(color);
		area.setOpaque(false);
		area.setEditable(false);
		area.setFocusable(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setBorder(null);
		final int width = WIDTH - STRIPE - 2 * CARD_PADDING;
		area.setSize(width, Short.MAX_VALUE);
		area.setPreferredSize(new Dimension(width, area.getPreferredSize().height));
		return area;
	}

	/** @param part from 0 to 1 */
	private static JComponent bar(double part)
	{
		final JComponent bar = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics graphics)
			{
				graphics.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
				graphics.fillRect(0, 0, getWidth(), getHeight());
				graphics.setColor(GOOD);
				graphics.fillRect(0, 0, (int) Math.round(getWidth() * Math.min(1, part)), getHeight());
			}
		};
		bar.setPreferredSize(new Dimension(0, BAR_HEIGHT));
		bar.setMinimumSize(new Dimension(0, BAR_HEIGHT));
		return bar;
	}

	private static JButton button(String text, Runnable action)
	{
		final JButton button = new JButton(text);
		button.setFont(FontManager.getRunescapeSmallFont());
		button.setFocusPainted(false);
		button.addActionListener((e) -> action.run());
		return button;
	}

	private void redraw()
	{
		revalidate();
		repaint();
	}

	private static String number(long n)
	{
		return String.format(Locale.US, "%,d", n);
	}

	private static String signed(long n)
	{
		return (n > 0 ? "+" : "") + number(n);
	}
}

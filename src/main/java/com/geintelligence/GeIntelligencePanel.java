package com.geintelligence;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;

/** The side panel. It only shows things: the player places every offer himself. */
class GeIntelligencePanel extends PluginPanel
{
	private static final int SIDE = 8;
	private static final int STRIPE = 3;
	private static final int LOGO = 27;
	private static final int SLOTS_IN_ROW = 4;
	private static final int CARD_WIDTH = PANEL_WIDTH - 2 * SIDE;
	private static final int TEXT_WIDTH = CARD_WIDTH - STRIPE - 2 * SIDE;
	private static final float BIG = 32f;

	private final ItemManager itemManager;
	private final ImageIcon logo = new ImageIcon(
		ImageUtil.loadImageResource(GeIntelligencePanel.class, "icon.png").getScaledInstance(LOGO, LOGO, Image.SCALE_SMOOTH));

	private Runnable refresh = () -> { };
	private BiConsumer<String, String> close = (id, how) -> { };
	/** What is in the Grand Exchange right now, null for a free slot. Null as a whole when we cannot see it. */
	private List<Slot> slots;
	private int selected = -1;
	/** What is on the screen, or null when that is something else, like the steps to link. */
	private Overview overview;

	@Inject
	GeIntelligencePanel(ItemManager itemManager)
	{
		this.itemManager = itemManager;
		setBorder(null);
		setLayout(new BorderLayout());
		setBackground(Style.NIGHT);
		if (getParent() != null)
		{
			getParent().setBackground(Style.NIGHT); // the space under our panel
		}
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

	void setSlots(List<Slot> slots)
	{
		this.slots = slots;
		if (overview != null)
		{
			showOverview(overview);
		}
	}

	void showSetup(boolean connected)
	{
		overview = null;
		final JPanel body = Style.column(Style.NIGHT);
		Style.put(body, wide("Follow your flips while you play", Style.INK, FontManager.getRunescapeBoldFont()), 10);
		Style.put(body, wide("Link your free account to start.", Style.QUIET, FontManager.getRunescapeSmallFont()), 4);
		Style.put(body, wide("1. Get a link code on our site.", Style.INK, FontManager.getRunescapeSmallFont()), 12);
		Style.put(body, wide("2. Open the settings of this plugin: click the wrench and search for GE Intelligence"
			+ (connected ? "." : ". Turn on Connect to GE Intelligence."), Style.INK, FontManager.getRunescapeSmallFont()), 6);
		Style.put(body, wide("3. Paste your code in Link code.", Style.INK, FontManager.getRunescapeSmallFont()), 6);
		Style.put(body, Style.goldButton("Get a link code", () -> LinkBrowser.browse(GeIntelligenceApi.SITE + "/account?runelite")), 14);
		addDiscord(body);
		show(body);
	}

	void showLoading()
	{
		showNote("Loading your flips...", false);
	}

	void showProblem()
	{
		showNote("We cannot reach GE Intelligence right now. We try again by ourselves.", true);
	}

	private void showNote(String note, boolean retry)
	{
		overview = null;
		final JPanel body = Style.column(Style.NIGHT);
		Style.put(body, wide(note, Style.QUIET, FontManager.getRunescapeSmallFont()), 12);
		if (retry)
		{
			Style.put(body, Style.goldButton("Try again", refresh), 12);
		}
		show(body);
	}

	void showOverview(Overview o)
	{
		overview = o;
		final JPanel body = Style.column(Style.NIGHT);
		final List<Overview.Flip> flips = o.running == null ? List.of() : o.running;
		if (slots != null)
		{
			addSlots(body, flips);
		}
		if (o.today != null)
		{
			addProfit(body, o.today);
		}
		if (o.week != null && Arrays.stream(o.week).anyMatch((day) -> day != 0))
		{
			final long total = Arrays.stream(o.week).sum();
			Style.put(body, row("Last 7 days", Style.signed(total) + " GP", total < 0 ? Style.LOSS : Style.GOOD), 10);
			Style.put(body, Style.week(o.week), 5);
		}

		final List<Overview.Flip> needsYou = flips.stream().filter(GeIntelligencePanel::needsYou).collect(Collectors.toList());
		if (!needsYou.isEmpty())
		{
			Style.put(body, section("Needs you", needsYou.size(), Style.LOSS, Style.NIGHT), 12);
			int gap = 6;
			for (Overview.Flip f : needsYou)
			{
				Style.put(body, taskCard(f), gap);
				gap = 5;
			}
		}

		// The slots show the rest already, except what is on another character
		final List<Overview.Flip> elsewhere = flips.stream().filter((f) -> !needsYou(f) && slotOf(f) == null).collect(Collectors.toList());
		if (!elsewhere.isEmpty())
		{
			Style.put(body, section(slots == null ? "Running" : "Somewhere else", elsewhere.size(), Style.LINE, Style.INK), 12);
			int gap = 6;
			for (Overview.Flip f : elsewhere)
			{
				Style.put(body, runningCard(f), gap);
				gap = 4;
			}
		}
		if (flips.isEmpty())
		{
			final JPanel empty = Style.column(Style.CARD);
			empty.setBorder(BorderFactory.createEmptyBorder(SIDE, SIDE, SIDE, SIDE));
			Style.put(empty, line("Pick a flip on the site and place the buy offer in the game. It shows up here by itself.",
				Style.QUIET, FontManager.getRunescapeSmallFont()), 0);
			Style.put(body, empty, 12);
		}

		Style.put(body, Style.goldButton("Find flips", () -> LinkBrowser.browse(GeIntelligenceApi.SITE)), 12);
		addDiscord(body);
		show(body);
	}

	private static boolean needsYou(Overview.Flip f)
	{
		return f.advice != null || f.gone || !f.placed;
	}

	/** The slot of this flip, or null when it is not in the Grand Exchange of this character. */
	private Slot slotOf(Overview.Flip f)
	{
		if (slots == null || f.slot == null || f.slot >= slots.size())
		{
			return null;
		}
		// The game can be a moment ahead of the site
		final Slot slot = slots.get(f.slot);
		return slot != null && slot.item == f.item && slot.buying == "buying".equals(f.stage) ? slot : null;
	}

	private void addSlots(JPanel body, List<Overview.Flip> flips)
	{
		final JPanel grid = new JPanel(new GridLayout(0, SLOTS_IN_ROW, 3, 3));
		grid.setOpaque(false);
		for (int i = 0; i < slots.size(); i++)
		{
			final int number = i;
			final Slot slot = slots.get(i);
			final Overview.Flip flip = flipIn(slot, flips);
			grid.add(new SlotBox(slot, slot != null && (slot.ended || flip != null && flip.advice != null), i == selected, itemManager, () ->
			{
				selected = selected == number ? -1 : number;
				showOverview(overview);
			}));
		}
		// Free-to-play has 3 slots: they stay as wide as the others
		for (int i = slots.size(); i < SLOTS_IN_ROW; i++)
		{
			final JPanel space = new JPanel();
			space.setOpaque(false);
			grid.add(space);
		}
		Style.put(body, grid, 9);

		final Slot slot = selected >= 0 && selected < slots.size() ? slots.get(selected) : null;
		if (slot != null)
		{
			Style.put(body, slotCard(slot, flipIn(slot, flips)), 5);
		}
	}

	private Overview.Flip flipIn(Slot slot, List<Overview.Flip> flips)
	{
		return slot == null ? null : flips.stream().filter((f) -> slotOf(f) == slot).findFirst().orElse(null);
	}

	private void addProfit(JPanel body, Overview.Today today)
	{
		Style.put(body, Style.small("Profit today", Style.QUIET), 10);

		final String amount = Style.signed(today.profit);
		Font font = FontManager.getRunescapeBoldFont().deriveFont(BIG);
		if (getFontMetrics(font).stringWidth(amount) > CARD_WIDTH - 28)
		{
			font = FontManager.getRunescapeBoldFont();
		}
		final JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		line.setOpaque(false);
		line.setAlignmentX(LEFT_ALIGNMENT);
		line.add(Style.label(amount, today.profit < 0 ? Style.LOSS : Style.GOOD, font));
		final JLabel unit = Style.bold("GP", Style.QUIET);
		unit.setBorder(BorderFactory.createEmptyBorder(font.getSize() > 16 ? 12 : 0, 5, 0, 0));
		line.add(unit);
		Style.put(body, line, 0);

		Style.put(body, Style.small(today.flips == 0 ? "No flips finished yet"
			: today.flips + (today.flips == 1 ? " flip" : " flips") + " finished, after tax", Style.QUIET), 0);
	}

	/** A flip that waits for the player: what to do is the first thing to read. */
	private JPanel taskCard(Overview.Flip f)
	{
		final JPanel card = Style.column(Style.CARD);
		card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, STRIPE, 0, 0, Style.LOSS),
			BorderFactory.createEmptyBorder(4, SIDE, 7, SIDE)));

		final JPanel top = new JPanel(new BorderLayout(6, 0));
		top.setOpaque(false);
		top.add(icon(f.item), BorderLayout.WEST);
		top.add(name(Style.bold(f.name, Style.INK)), BorderLayout.CENTER);
		if (f.placed && !f.gone)
		{
			top.add(Style.small(Style.since(f.since), Style.QUIET), BorderLayout.EAST);
		}
		Style.put(card, top, 0);

		final String title;
		final String text;
		if (f.gone)
		{
			title = "Not in your Grand Exchange";
			text = "We missed how this offer ended. Did you buy all " + Style.number(f.qty) + "?";
		}
		else if (f.advice != null)
		{
			title = f.advice.title;
			text = f.advice.text;
		}
		else
		{
			title = "Sell for " + Style.number(f.sell) + " each";
			text = "You bought " + Style.number(f.qty) + ". Now place your sell offer.";
		}
		Style.put(card, line(title, Style.GOLD, FontManager.getRunescapeBoldFont()), 2);
		Style.put(card, line(text, Style.QUIET, FontManager.getRunescapeSmallFont()), 2);

		if (f.gone || !f.placed)
		{
			final JPanel links = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
			links.setOpaque(false);
			links.add(f.gone ? Style.link("I bought them all", Style.INK, () -> close.accept(f.id, "bought"))
				: Style.link("Already sold", Style.INK, () -> close.accept(f.id, "sold")));
			final JComponent remove = Style.link("Remove", Style.INK, () -> close.accept(f.id, "remove"));
			final JPanel space = new JPanel(new BorderLayout());
			space.setOpaque(false);
			space.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 0));
			space.add(remove);
			links.add(space);
			Style.put(card, links, 3);
		}
		return card;
	}

	/** The slot that the player clicked. {@code f} is null when it is not one of the flips. */
	private JPanel slotCard(Slot slot, Overview.Flip f)
	{
		final JPanel card = Style.column(Style.CARD);
		Style.put(card, top(slot.item, slot.name, f == null ? null : Style.since(f.since), offer(slot.buying, slot.done, slot.total)), 0);
		Style.put(card, Style.bar(slot.part(), slot.buying ? Style.GOLD : Style.GOOD), 0);

		final JPanel more = Style.column(Style.CARD);
		more.setBorder(BorderFactory.createEmptyBorder(5, SIDE + 2, 6, SIDE + 1));
		if (f != null)
		{
			addPrices(more, f);
		}
		else
		{
			Style.put(more, row(slot.buying ? "Buy for" : "Sell for", Style.number(slot.price) + " each", Style.INK), 0);
			Style.put(more, Style.small(slot.ended ? "Collect it in the Grand Exchange" : "Not one of your flips", Style.QUIET), 2);
		}
		Style.put(card, more, 0);
		return card;
	}

	/** A flip that goes well, but not in a slot that we can show. */
	private JPanel runningCard(Overview.Flip f)
	{
		final boolean buying = "buying".equals(f.stage);
		final long done = f.progress == null ? 0 : f.progress.done;
		final long total = f.progress == null ? f.qty : f.progress.total;
		final JPanel card = Style.column(Style.CARD);
		Style.put(card, top(f.item, f.name, Style.since(f.since), offer(buying, done, total)), 0);
		Style.put(card, Style.bar(total <= 0 ? 0 : (double) done / total, buying ? Style.GOLD : Style.GOOD), 0);
		return card;
	}

	private static String offer(boolean buying, long done, long total)
	{
		return (buying ? "Buying " : "Selling ") + Style.number(done) + " of " + Style.number(total);
	}

	private JPanel top(int item, String name, String since, String text)
	{
		final JPanel top = new JPanel(new BorderLayout(6, 0));
		top.setOpaque(false);
		top.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 7));
		top.add(icon(item), BorderLayout.WEST);
		final JPanel words = Style.column(Style.CARD);
		words.setOpaque(false);
		final JPanel first = new JPanel(new BorderLayout(4, 0));
		first.setOpaque(false);
		first.add(name(Style.small(name, Style.INK)), BorderLayout.CENTER);
		if (since != null)
		{
			first.add(Style.small(since, Style.QUIET), BorderLayout.EAST);
		}
		Style.put(words, first, 0);
		Style.put(words, Style.small(text, Style.QUIET), 0);
		top.add(words, BorderLayout.CENTER);
		return top;
	}

	private static void addPrices(JPanel more, Overview.Flip f)
	{
		Style.put(more, row("buying".equals(f.stage) ? "Buy for" : "Bought for", Style.number(f.buy) + " each", Style.INK), 0);
		Style.put(more, row("Sell for", Style.number(f.sell) + " each", Style.INK), 1);
		Style.put(more, row("Profit after tax", Style.signed(f.profit) + " GP", f.profit < 0 ? Style.LOSS : Style.GOOD), 1);
	}

	// ---- The pieces

	private void show(JPanel body)
	{
		body.setBorder(BorderFactory.createEmptyBorder(0, SIDE, SIDE, SIDE));
		removeAll();
		add(header(), BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		revalidate();
		repaint();
	}

	private JPanel header()
	{
		final JPanel header = new JPanel(new BorderLayout(7, 0));
		header.setBackground(Style.CARD);
		header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Style.GOLD),
			BorderFactory.createEmptyBorder(6, SIDE, 7, SIDE)));
		header.add(new JLabel(logo), BorderLayout.WEST);
		header.add(Style.bold("GE Intelligence", Style.INK), BorderLayout.CENTER);
		return header;
	}

	private static JPanel section(String title, int count, Color color, Color ink)
	{
		final JPanel section = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		section.setOpaque(false);
		section.add(Style.bold(title, Style.INK));
		final JLabel number = Style.small(String.valueOf(count), ink);
		number.setOpaque(true);
		number.setBackground(color);
		number.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));
		final JPanel space = new JPanel(new BorderLayout());
		space.setOpaque(false);
		space.setBorder(BorderFactory.createEmptyBorder(0, 7, 0, 0));
		space.add(number);
		section.add(space);
		return section;
	}

	private static void addDiscord(JPanel body)
	{
		Style.put(body, Style.link("Join our Discord", Style.QUIET, () -> LinkBrowser.browse(GeIntelligenceApi.SITE + "/discord")), 5);
	}

	/** Text inside a card. */
	private static JComponent line(String text, Color color, Font font)
	{
		return Style.text(text, color, font, TEXT_WIDTH);
	}

	/** Text next to the cards, so with more room. */
	private static JComponent wide(String text, Color color, Font font)
	{
		return Style.text(text, color, font, CARD_WIDTH);
	}

	private static JPanel row(String left, String right, Color color)
	{
		final JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.add(Style.small(left, Style.QUIET), BorderLayout.WEST);
		row.add(Style.small(right, color), BorderLayout.EAST);
		return row;
	}

	/** A long name is cut off instead of making the card wider. */
	private static JLabel name(JLabel label)
	{
		label.setPreferredSize(new Dimension(0, label.getPreferredSize().height));
		return label;
	}

	/** The picture of the item. It opens the price graph on the site. */
	private JLabel icon(int item)
	{
		final JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		icon.setToolTipText("Open the price graph");
		icon.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		itemManager.getImage(item).addTo(icon);
		icon.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				LinkBrowser.browse(GeIntelligenceApi.SITE + "/item/" + item);
			}
		});
		return icon;
	}
}

package com.geintelligence;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.inject.Provides;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.api.WorldType;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;
import okhttp3.Call;

/**
 * Follows your flips on GE Intelligence while you play. It only looks at your Grand Exchange offers: it never
 * clicks, types or changes anything in the game.
 */
@PluginDescriptor(
	name = "GE Intelligence",
	description = "Follows your Grand Exchange flips on GE Intelligence, with your profit and Discord messages",
	tags = {"grand exchange", "ge", "flip", "flipping", "merch", "profit", "discord"}
)
public class GeIntelligencePlugin extends Plugin
{
	/** After a login the game sends all offers again. This many ticks later that is over. */
	private static final int SETTLE_TICKS = 5;
	/** One tick is 0.6 seconds. Tells the site that we still see your offers. */
	private static final int HEARTBEAT_TICKS = 500;
	private static final int RETRY_TICKS = 50;
	/** About a minute: often enough for prices, and only while the panel is open. */
	private static final int PANEL_TICKS = 100;
	/** Several slots often change together, so they go in one message. */
	private static final int COLLECT_TICKS = 2;

	private static final String NORMAL = "6b4fc9";
	private static final String ALERT = "d0450c";

	private static final int MEMBER_SLOTS = 8;
	private static final int FREE_SLOTS = 3;

	private static final int OK = 200;
	private static final int NOT_LINKED = 401;
	private static final int WRONG_CODE = 404;

	@Inject
	private Client client;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private GeIntelligenceConfig config;

	@Inject
	private GeIntelligenceApi api;

	@Inject
	private Gson gson;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private GeIntelligencePanel panel;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private PriceOverlay priceOverlay;

	@Inject
	private Notifier notifier;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	private final OfferTracker tracker = new OfferTracker();

	private int ticks;
	private int sendAt;
	private volatile boolean busy;
	private volatile boolean failed;
	private volatile boolean justLinked;
	private volatile boolean delivered;
	private volatile Call call;
	/** The code we are using, or that worked: the settings screen can save the same text twice. */
	private volatile String usedCode = "";

	private NavigationButton button;
	/** The buy offer on the screen, and when we ask again for its price. */
	private int buying;
	private boolean slotsChanged;
	private int buyingAt;
	private int panelAt;
	private volatile Call panelCall;
	private volatile boolean hasOverview;
	private volatile String character;
	/** Counts the questions, so an old answer never replaces a newer one. */
	private final AtomicInteger question = new AtomicInteger();

	@Provides
	GeIntelligenceConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(GeIntelligenceConfig.class);
	}

	@Override
	protected void startUp()
	{
		ticks = 0;
		sendAt = SETTLE_TICKS;
		busy = false;
		failed = false;
		justLinked = false;
		delivered = false;
		hasOverview = false;

		panel.setActions(this::refreshPanel, this::closeFlip);
		button = NavigationButton.builder()
			.tooltip("GE Intelligence")
			.icon(ImageUtil.loadImageResource(GeIntelligencePlugin.class, "icon.png"))
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(button);
		overlayManager.add(priceOverlay);
		refreshPanel();
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(button);
		overlayManager.remove(priceOverlay);
		priceOverlay.setBid(-1, null);
		priceOverlay.setAsks(Collections.emptyList());
		question.incrementAndGet();
		final Call asking = panelCall;
		if (asking != null)
		{
			asking.cancel();
		}
		final Call running = call;
		if (running != null)
		{
			running.cancel();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGING_IN || event.getGameState() == GameState.HOPPING
			|| event.getGameState() == GameState.LOGIN_SCREEN)
		{
			ticks = 0;
			sendAt = SETTLE_TICKS;
			buying = 0;
		}
	}

	@Subscribe
	public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged event)
	{
		// The game clears all slots when you log out or hop; that says nothing about your offers
		if (event.getOffer().getState() == GrandExchangeOfferState.EMPTY && client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		tracker.update(event.getSlot(), event.getOffer(), ticks >= SETTLE_TICKS, followed());
		sendAt = Math.max(SETTLE_TICKS, ticks + COLLECT_TICKS);
		slotsChanged = true;
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		ticks++;
		if (failed)
		{
			failed = false;
			sendAt = ticks + RETRY_TICKS;
		}
		if (delivered)
		{
			delivered = false;
			if (tracker.delivered(client.getGrandExchangeOffers()))
			{
				sendAt = Math.min(sendAt, Math.max(SETTLE_TICKS, ticks));
			}
		}
		if (justLinked)
		{
			justLinked = false;
			sendAt = SETTLE_TICKS;
		}
		if (ticks == SETTLE_TICKS)
		{
			// Everything that is here by now was placed before we were looking
			final GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
			for (int slot = 0; offers != null && slot < offers.length; slot++)
			{
				tracker.update(slot, offers[slot], false, followed());
			}
			slotsChanged = true;
		}
		if (slotsChanged && ticks >= SETTLE_TICKS)
		{
			slotsChanged = false;
			showSlots();
		}
		if (ticks >= panelAt || panelAt > ticks + PANEL_TICKS)
		{
			panelAt = ticks + PANEL_TICKS;
			if (panel.isShowing())
			{
				refreshPanel();
			}
		}
		askForBid();
		if (ticks < sendAt || busy || !config.connect() || config.token().isEmpty())
		{
			return;
		}
		if (followed() == -1)
		{
			return;
		}

		final JsonObject body = new JsonObject();
		character = fingerprint(client.getAccountHash());
		body.addProperty("character", character);
		body.addProperty("all", config.followAll());
		body.add("offers", tracker.toJson(client.getGrandExchangeOffers(), client.getAccountHash()));
		sendAt = ticks + HEARTBEAT_TICKS;
		busy = true;
		call = api.sendOffers(config.token(), body, this::afterOffers);
	}

	/** The panel shows the slots straight from the game, so they are never behind. */
	private void showSlots()
	{
		final GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers == null || RuneScapeProfileType.getCurrent(client) != RuneScapeProfileType.STANDARD)
		{
			SwingUtilities.invokeLater(() -> panel.setSlots(null));
			return;
		}
		final int count = client.getWorldType().contains(WorldType.MEMBERS) ? MEMBER_SLOTS : FREE_SLOTS;
		final List<Slot> slots = new ArrayList<>();
		for (int i = 0; i < Math.min(count, offers.length); i++)
		{
			final boolean empty = offers[i] == null || offers[i].getState() == GrandExchangeOfferState.EMPTY || offers[i].getItemId() <= 0;
			slots.add(empty ? null : new Slot(offers[i], itemManager.getItemComposition(offers[i].getItemId()).getName()));
		}
		SwingUtilities.invokeLater(() -> panel.setSlots(slots));
	}

	/** The player opened a buy offer: look up what we recommend for that item. */
	private void askForBid()
	{
		final int item = config.showPrice() && followed() != -1 ? priceOverlay.buying() : -1;
		if (item <= 0)
		{
			buying = 0;
			return;
		}
		if (item == buying && ticks < buyingAt)
		{
			return;
		}
		buying = item;
		buyingAt = ticks + PANEL_TICKS;
		api.bid(config.token(), item, (status, answer) ->
		{
			if (status != OK)
			{
				return;
			}
			try
			{
				priceOverlay.setBid(item, gson.fromJson(answer.get("bid"), Bid.class));
			}
			catch (JsonParseException e)
			{
				// Then there is no price on the screen
			}
		});
	}

	/** The character that the site follows, or -1. Leagues, Deadman and the like have a Grand Exchange of their own. */
	private long followed()
	{
		return config.connect() && !config.token().isEmpty() && RuneScapeProfileType.getCurrent(client) == RuneScapeProfileType.STANDARD
			? client.getAccountHash() : -1;
	}

	private void afterOffers(int status, JsonObject answer)
	{
		busy = false;
		if (status == NOT_LINKED)
		{
			configManager.unsetConfiguration(GeIntelligenceConfig.GROUP, GeIntelligenceConfig.TOKEN);
			priceOverlay.setAsks(Collections.emptyList());
			refreshPanel();
			say("The link with your account is gone. Get a new link code on " + GeIntelligenceApi.SITE + "/account?runelite");
			return;
		}
		if (status != OK)
		{
			failed = true;
			return;
		}
		delivered = true;
		final JsonElement messages = answer.get("messages");
		if (config.chatMessages() && messages instanceof JsonArray)
		{
			for (JsonElement message : (JsonArray) messages)
			{
				say(message.getAsString());
			}
		}
		showAlerts(answer.get("alerts"));
		try
		{
			final Ask[] asks = gson.fromJson(answer.get("asks"), Ask[].class);
			if (asks != null)
			{
				priceOverlay.setAsks(Arrays.asList(asks));
			}
		}
		catch (JsonParseException e)
		{
			// Then the old prices stay until the next message
		}
		if (panel.isShowing())
		{
			refreshPanel();
		}
	}

	private void showAlerts(JsonElement alerts)
	{
		if (!config.priceAlerts().isEnabled() || !(alerts instanceof JsonArray))
		{
			return;
		}
		for (JsonElement alert : (JsonArray) alerts)
		{
			final String text = alert.getAsString();
			say(text, ALERT);
			clientThread.invoke(() -> notifier.notify(config.priceAlerts(), "GE Intelligence: " + text));
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!GeIntelligenceConfig.GROUP.equals(event.getGroup())
			|| !(GeIntelligenceConfig.LINK_CODE.equals(event.getKey()) || GeIntelligenceConfig.CONNECT.equals(event.getKey())))
		{
			return;
		}
		if (GeIntelligenceConfig.CONNECT.equals(event.getKey()))
		{
			refreshPanel();
		}
		final String code = config.linkCode().trim();
		if (code.isEmpty())
		{
			return;
		}
		if (!config.connect())
		{
			say("Turn on \"Connect to GE Intelligence\" to use your link code.");
			return;
		}
		if (code.equals(usedCode))
		{
			if (!config.token().isEmpty())
			{
				configManager.unsetConfiguration(GeIntelligenceConfig.GROUP, GeIntelligenceConfig.LINK_CODE);
			}
			return;
		}
		usedCode = code;
		call = api.link(code, this::afterLink);
	}

	private void afterLink(int status, JsonObject answer)
	{
		if (status == OK && answer.has("token") && answer.has("name"))
		{
			configManager.setConfiguration(GeIntelligenceConfig.GROUP, GeIntelligenceConfig.TOKEN, answer.get("token").getAsString());
			configManager.unsetConfiguration(GeIntelligenceConfig.GROUP, GeIntelligenceConfig.LINK_CODE);
			justLinked = true;
			refreshPanel();
			say("Linked to the account of " + answer.get("name").getAsString() + ". We follow your flips from now on.");
			return;
		}
		usedCode = ""; // so the player can try it again
		say(status == WRONG_CODE
			? "That link code does not work anymore. Get a new one on " + GeIntelligenceApi.SITE + "/account?runelite"
			: "We could not reach GE Intelligence. Please try your link code again later.");
	}

	// ---- The side panel

	/** Safe to call from any thread. */
	private void refreshPanel()
	{
		final int mine = question.incrementAndGet();
		if (!config.connect() || config.token().isEmpty())
		{
			hasOverview = false;
			final boolean connected = config.connect();
			SwingUtilities.invokeLater(() -> panel.showSetup(connected));
			return;
		}
		if (!hasOverview)
		{
			SwingUtilities.invokeLater(panel::showLoading);
		}

		final JsonObject body = new JsonObject();
		if (character != null)
		{
			body.addProperty("character", character);
		}
		body.addProperty("midnight", LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
		panelCall = api.panel(config.token(), body, (status, answer) -> afterPanel(mine, status, answer));
	}

	private void afterPanel(int mine, int status, JsonObject answer)
	{
		if (mine != question.get())
		{
			return;
		}
		Overview overview = null;
		if (status == OK)
		{
			try
			{
				overview = gson.fromJson(answer, Overview.class);
			}
			catch (JsonParseException e)
			{
				// Treated like no answer
			}
		}
		if (overview == null)
		{
			// Keep what is on the screen when one look fails; the next one is within a minute
			if (status == NOT_LINKED)
			{
				hasOverview = false;
				SwingUtilities.invokeLater(() -> panel.showSetup(true));
			}
			else if (!hasOverview)
			{
				SwingUtilities.invokeLater(panel::showProblem);
			}
			return;
		}
		final Overview shown = overview;
		hasOverview = true;
		SwingUtilities.invokeLater(() -> panel.showOverview(shown));
	}

	private void closeFlip(String id, String how)
	{
		api.closeFlip(config.token(), id, how, (status, answer) -> refreshPanel());
	}

	private void say(String text)
	{
		say(text, NORMAL);
	}

	private void say(String text, String color)
	{
		// Text from the internet must not be able to add colours or icons
		final String clean = text.replace("<", "").replace(">", "");
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage("<col=" + color + ">[GE Intelligence] " + (color.equals(ALERT) ? clean + "</col>" : "</col>" + clean))
			.build());
	}

	/** Keeps your characters apart without telling the site who they are. */
	private static String fingerprint(long accountHash)
	{
		try
		{
			final byte[] hash = MessageDigest.getInstance("SHA-256")
				.digest(("ge-intelligence:" + accountHash).getBytes(StandardCharsets.UTF_8));
			final StringBuilder text = new StringBuilder();
			for (int i = 0; i < 8; i++)
			{
				text.append(String.format("%02x", hash[i]));
			}
			return text.toString();
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException(e); // every Java has SHA-256
		}
	}
}

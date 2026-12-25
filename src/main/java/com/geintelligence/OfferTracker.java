package com.geintelligence;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;

/**
 * Remembers for every Grand Exchange slot if we saw the player place the offer. Offers that were already
 * there at login are not new flips.
 */
class OfferTracker
{
	private static final int SLOTS = 8;

	private final String[] offers = new String[SLOTS];
	private final boolean[] finished = new boolean[SLOTS];
	private final boolean[] live = new boolean[SLOTS];
	/** Offers that ended and that the site does not know about yet: the player may collect them right away. */
	private final JsonObject[] ended = new JsonObject[SLOTS];
	private final long[] endedBy = new long[SLOTS];
	/** What was in the last message. */
	private final JsonObject[] sent = new JsonObject[SLOTS];

	/**
	 * @param settled false during the first moments after a login, when the game sends all offers again
	 * @param account the character, or -1 when the site does not follow this one
	 */
	void update(int slot, GrandExchangeOffer offer, boolean settled, long account)
	{
		if (slot < 0 || slot >= SLOTS)
		{
			return;
		}
		if (isEmpty(offer))
		{
			offers[slot] = null;
			finished[slot] = false;
			live[slot] = false;
			return;
		}

		final String key = key(offer);
		final boolean done = !isOpen(offer.getState());
		// The same offer once more is a new one when the last one was already finished
		if (!key.equals(offers[slot]) || (finished[slot] && !done))
		{
			live[slot] = settled;
		}
		offers[slot] = key;
		finished[slot] = done;
		if (done && account != -1)
		{
			ended[slot] = json(slot, offer);
			endedBy[slot] = account;
		}
	}

	/**
	 * The site has the last message.
	 *
	 * @return true when there is more to tell right away
	 */
	boolean delivered(GrandExchangeOffer[] current)
	{
		boolean more = false;
		for (int slot = 0; slot < SLOTS; slot++)
		{
			if (sent[slot] == null)
			{
				continue;
			}
			if (sent[slot].equals(ended[slot]))
			{
				ended[slot] = null;
			}
			final boolean same = current != null && slot < current.length && !isEmpty(current[slot]) && sent[slot].equals(json(slot, current[slot]));
			more |= !same;
			sent[slot] = null;
		}
		return more;
	}

	/** All slots in one message, so a message that gets lost does no harm. */
	JsonArray toJson(GrandExchangeOffer[] current, long account)
	{
		final JsonArray list = new JsonArray();
		for (int slot = 0; current != null && slot < Math.min(current.length, SLOTS); slot++)
		{
			sent[slot] = null;
			if (ended[slot] != null && endedBy[slot] == account)
			{
				// First how the last offer ended; a new one in this slot goes in the next message
				sent[slot] = ended[slot];
				list.add(ended[slot]);
				continue;
			}
			final GrandExchangeOffer offer = current[slot];
			if (isEmpty(offer) || offer.getItemId() <= 0 || offer.getTotalQuantity() <= 0)
			{
				continue;
			}
			list.add(json(slot, offer));
		}
		return list;
	}

	private JsonObject json(int slot, GrandExchangeOffer offer)
	{
		final JsonObject o = new JsonObject();
		o.addProperty("slot", slot);
		o.addProperty("side", isBuy(offer.getState()) ? "buy" : "sell");
		o.addProperty("item", offer.getItemId());
		o.addProperty("total", offer.getTotalQuantity());
		o.addProperty("price", offer.getPrice());
		o.addProperty("done", offer.getQuantitySold());
		o.addProperty("spent", offer.getSpent());
		o.addProperty("status", status(offer.getState()));
		o.addProperty("live", live[slot] && key(offer).equals(offers[slot]));
		return o;
	}

	private static boolean isEmpty(GrandExchangeOffer offer)
	{
		return offer == null || offer.getState() == GrandExchangeOfferState.EMPTY;
	}

	private static boolean isOpen(GrandExchangeOfferState state)
	{
		return state == GrandExchangeOfferState.BUYING || state == GrandExchangeOfferState.SELLING;
	}

	private static boolean isBuy(GrandExchangeOfferState state)
	{
		return state == GrandExchangeOfferState.BUYING
			|| state == GrandExchangeOfferState.BOUGHT
			|| state == GrandExchangeOfferState.CANCELLED_BUY;
	}

	private static String status(GrandExchangeOfferState state)
	{
		if (isOpen(state))
		{
			return "open";
		}
		return state == GrandExchangeOfferState.BOUGHT || state == GrandExchangeOfferState.SOLD ? "done" : "cancelled";
	}

	private static String key(GrandExchangeOffer offer)
	{
		return isBuy(offer.getState()) + ":" + offer.getItemId() + ":" + offer.getTotalQuantity() + ":" + offer.getPrice();
	}
}

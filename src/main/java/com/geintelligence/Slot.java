package com.geintelligence;

import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;

/** One slot of the Grand Exchange, as it is in the game right now. */
class Slot
{
	final int item;
	final String name;
	final boolean buying;
	/** Bought, sold or cancelled: it waits to be collected. */
	final boolean ended;
	final boolean cancelled;
	final long done;
	final long total;
	final long price;

	Slot(GrandExchangeOffer offer, String name)
	{
		final GrandExchangeOfferState state = offer.getState();
		this.name = name;
		item = offer.getItemId();
		buying = state == GrandExchangeOfferState.BUYING || state == GrandExchangeOfferState.BOUGHT || state == GrandExchangeOfferState.CANCELLED_BUY;
		cancelled = state == GrandExchangeOfferState.CANCELLED_BUY || state == GrandExchangeOfferState.CANCELLED_SELL;
		ended = cancelled || state == GrandExchangeOfferState.BOUGHT || state == GrandExchangeOfferState.SOLD;
		done = offer.getQuantitySold();
		total = offer.getTotalQuantity();
		price = offer.getPrice();
	}

	double part()
	{
		return total <= 0 ? 0 : (double) done / total;
	}

	/** Short, for in the slot. */
	String progress()
	{
		if (ended)
		{
			return cancelled ? "Stopped" : "Done";
		}
		return (int) (100 * part()) + "%";
	}
}

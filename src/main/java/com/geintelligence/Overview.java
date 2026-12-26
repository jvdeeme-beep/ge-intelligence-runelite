package com.geintelligence;

import java.util.List;

/** What the site tells the side panel. The names are those of the answer from the server. */
class Overview
{
	List<Flip> running;
	Today today;
	/** The profit of the last 7 days, today last. */
	long[] week;

	static class Flip
	{
		String id;
		int item;
		String name;
		long qty;
		String stage;
		long since;
		long buy;
		long sell;
		long profit;
		boolean placed;
		boolean gone;
		Advice advice;
		Progress progress;
		/** Its slot in the game, or null when it is somewhere else, like on another character. */
		Integer slot;
	}

	static class Progress
	{
		long done;
		long total;
	}

	static class Advice
	{
		String title;
		String text;
	}

	static class Today
	{
		int flips;
		long profit;
	}
}

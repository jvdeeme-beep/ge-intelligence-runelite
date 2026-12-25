package com.geintelligence;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.util.function.BiConsumer;
import javax.inject.Inject;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Talks to ge-intelligence.vercel.app. Nothing is sent before the player turned "Connect" on. */
class GeIntelligenceApi
{
	/** No answer at all: no internet, or the site is down. */
	static final int NO_ANSWER = 0;

	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
	static final String SITE = "https://ge-intelligence.vercel.app";

	private final OkHttpClient http;
	private final Gson gson;

	@Inject
	GeIntelligenceApi(OkHttpClient http, Gson gson)
	{
		this.http = http;
		this.gson = gson;
	}

	/** Trades the code from the site for a key. */
	Call link(String code, BiConsumer<Integer, JsonObject> done)
	{
		final JsonObject body = new JsonObject();
		body.addProperty("code", code);
		return post("/api/plugin/link", null, body, done);
	}

	Call sendOffers(String token, JsonObject offers, BiConsumer<Integer, JsonObject> done)
	{
		return post("/api/plugin/offers", token, offers, done);
	}

	Call panel(String token, JsonObject question, BiConsumer<Integer, JsonObject> done)
	{
		return post("/api/plugin/panel", token, question, done);
	}

	/** What to buy an item for. */
	Call bid(String token, int item, BiConsumer<Integer, JsonObject> done)
	{
		final JsonObject body = new JsonObject();
		body.addProperty("item", item);
		return post("/api/plugin/buy", token, body, done);
	}

	/** @param how "bought", "sold" or "remove" */
	Call closeFlip(String token, String id, String how, BiConsumer<Integer, JsonObject> done)
	{
		final JsonObject body = new JsonObject();
		body.addProperty("id", id);
		body.addProperty("how", how);
		return post("/api/plugin/flip", token, body, done);
	}

	/** {@code done} gets the status and the answer, on a thread of the http client. */
	private Call post(String path, String token, JsonObject body, BiConsumer<Integer, JsonObject> done)
	{
		final Request.Builder request = new Request.Builder()
			.url(SITE + path)
			.header("User-Agent", "GE-Intelligence-RuneLite/1.1")
			.post(RequestBody.create(JSON, gson.toJson(body)));
		if (token != null)
		{
			request.header("Authorization", "Bearer " + token);
		}

		final Call call = http.newCall(request.build());
		call.enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				done.accept(NO_ANSWER, new JsonObject());
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				JsonObject answer = null;
				int status = response.code();
				try (ResponseBody text = response.body())
				{
					answer = text == null ? null : gson.fromJson(text.string(), JsonObject.class);
				}
				catch (IOException | JsonParseException e)
				{
					status = NO_ANSWER;
				}
				done.accept(status, answer == null ? new JsonObject() : answer);
			}
		});
		return call;
	}
}

package com.oflisentil.client.friends;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Sunucudan gelen arkadaş listesinin anlık görüntüsü. */
public final class FriendsData {
	public record Friend(String name, String tag, String handle, boolean online) {}

	public static final FriendsData EMPTY = new FriendsData(List.of(), List.of(), List.of());

	public final List<Friend> friends;
	public final List<Friend> incoming;
	public final List<Friend> outgoing;

	private FriendsData(List<Friend> friends, List<Friend> incoming, List<Friend> outgoing) {
		this.friends = friends;
		this.incoming = incoming;
		this.outgoing = outgoing;
	}

	public static FriendsData fromJson(JsonObject json) {
		return new FriendsData(parse(json, "friends"), parse(json, "incoming"), parse(json, "outgoing"));
	}

	private static List<Friend> parse(JsonObject json, String key) {
		List<Friend> result = new ArrayList<>();
		if (!json.has(key)) return result;
		for (JsonElement element : json.getAsJsonArray(key)) {
			JsonObject o = element.getAsJsonObject();
			result.add(new Friend(
					o.get("name").getAsString(),
					o.get("tag").getAsString(),
					o.get("handle").getAsString(),
					o.has("online") && o.get("online").getAsBoolean()));
		}
		return result;
	}
}

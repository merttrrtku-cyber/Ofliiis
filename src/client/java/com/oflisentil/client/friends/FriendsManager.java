package com.oflisentil.client.friends;

import com.google.gson.JsonObject;
import com.oflisentil.Oflisentil;
import com.oflisentil.client.account.AccountManager;
import com.oflisentil.client.network.ApiClient;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Arkadaş listesini sunucudan çeker ve istek gönderme/kabul/silme işlemlerini yapar.
 * Arka planda 30 saniyede bir listeyi yeniler; bu yenileme aynı zamanda
 * sunucuya "ben online'ım" bilgisini de verir.
 */
public class FriendsManager {
	private final ApiClient api;
	private final AccountManager accounts;
	private volatile FriendsData data = FriendsData.EMPTY;

	private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
		Thread thread = new Thread(task, "oflisentil-friends");
		thread.setDaemon(true);
		return thread;
	});

	public FriendsManager(ApiClient api, AccountManager accounts) {
		this.api = api;
		this.accounts = accounts;
	}

	public FriendsData data() {
		return data;
	}

	public void startPolling() {
		scheduler.scheduleWithFixedDelay(() -> {
			try {
				if (accounts.get().isPresent()) {
					refresh().exceptionally(error -> null);
				}
			} catch (RuntimeException e) {
				Oflisentil.LOGGER.warn("Arkadaş listesi yenilenemedi.", e);
			}
		}, 5, 30, TimeUnit.SECONDS);
	}

	public CompletableFuture<Void> refresh() {
		return send("/friends", null);
	}

	public CompletableFuture<Void> request(String handle) {
		return send("/friends/request", handle);
	}

	public CompletableFuture<Void> accept(String handle) {
		return send("/friends/accept", handle);
	}

	/** Arkadaşlıktan çıkarır, gelen isteği reddeder ya da gönderilen isteği iptal eder. */
	public CompletableFuture<Void> remove(String handle) {
		return send("/friends/remove", handle);
	}

	private CompletableFuture<Void> send(String path, String handle) {
		Optional<AccountManager.Account> account = accounts.get();
		if (account.isEmpty()) {
			return CompletableFuture.failedFuture(
					new ApiClient.ApiException(0, "Hesap yok. Sunucuya bağlanılamadı."));
		}
		String token = account.get().token;

		CompletableFuture<JsonObject> call;
		if (handle == null) {
			call = api.get(path, token);
		} else {
			JsonObject body = new JsonObject();
			body.addProperty("handle", handle);
			call = api.post(path, body, token);
		}
		return call.thenAccept(json -> data = FriendsData.fromJson(json));
	}
}

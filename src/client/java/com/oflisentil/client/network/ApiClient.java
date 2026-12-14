package com.oflisentil.client.network;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** OfliSentil sunucusuyla HTTP uzerinden konusur. Hepsi arka planda (asenkron) calisir. */
public class ApiClient {
	private static final Gson GSON = new Gson();

	private final HttpClient http = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(5))
			.build();
	private final String baseUrl;

	public ApiClient(String baseUrl) {
		this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
	}

	/** Sunucu hata dondurursa (4xx/5xx) bu exception ile haber verilir. */
	public static class ApiException extends RuntimeException {
		public final int status;

		public ApiException(int status, String message) {
			super(message);
			this.status = status;
		}
	}

	public CompletableFuture<JsonObject> post(String path, JsonObject body, String token) {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
				.timeout(Duration.ofSeconds(10))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body)));
		if (token != null) builder.header("Authorization", "Bearer " + token);
		return send(builder.build());
	}

	public CompletableFuture<JsonObject> get(String path, String token) {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
				.timeout(Duration.ofSeconds(10))
				.GET();
		if (token != null) builder.header("Authorization", "Bearer " + token);
		return send(builder.build());
	}

	private CompletableFuture<JsonObject> send(HttpRequest request) {
		return http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
			JsonObject json;
			try {
				json = JsonParser.parseString(response.body()).getAsJsonObject();
			} catch (RuntimeException e) {
				throw new ApiException(response.statusCode(), "Sunucudan anlasilmayan cevap geldi.");
			}
			if (response.statusCode() >= 400) {
				String message = json.has("error") ? json.get("error").getAsString() : "Hata";
				throw new ApiException(response.statusCode(), message);
			}
			return json;
		});
	}
}

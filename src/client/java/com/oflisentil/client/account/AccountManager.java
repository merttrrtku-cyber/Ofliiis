package com.oflisentil.client.account;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.oflisentil.Oflisentil;
import com.oflisentil.client.network.ApiClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Oyuncunun OfliSentil hesabini yonetir.
 *
 * Ilk acilista sunucudan bir kimlik (ornek: Mert#1234) ve gizli bir token alir,
 * .minecraft/config/oflisentil-account.json dosyasina kaydeder.
 * Sonraki acilislarda ayni hesap kullanilir. Bu dosyayi kimseyle PAYLASMA:
 * icindeki token senin sifren gibidir.
 */
public class AccountManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** Cihazda saklanan hesap bilgisi. */
	public static class Account {
		public String name;
		public String tag;
		public String handle;
		public String token;
	}

	private final ApiClient api;
	private final Path accountFile =
			FabricLoader.getInstance().getConfigDir().resolve("oflisentil-account.json");
	private volatile Account account;

	public AccountManager(ApiClient api) {
		this.api = api;
	}

	public Optional<Account> get() {
		return Optional.ofNullable(account);
	}

	/**
	 * Kayitli hesap varsa yukler, yoksa sunucuda yeni hesap acar.
	 * Arka planda calisir, oyunu dondurmaz.
	 *
	 * @param playerName oyundaki kullanici adi (3-16 harf/rakam/_ degilse "Player" kullanilir)
	 */
	public CompletableFuture<Account> ensureRegistered(String playerName) {
		Account saved = readSaved();
		if (saved != null) {
			account = saved;
			return CompletableFuture.completedFuture(saved);
		}

		String name = playerName != null && playerName.matches("[A-Za-z0-9_]{3,16}") ? playerName : "Player";
		JsonObject body = new JsonObject();
		body.addProperty("name", name);

		return api.post("/register", body, null).thenApply(json -> {
			Account created = new Account();
			created.name = json.get("name").getAsString();
			created.tag = json.get("tag").getAsString();
			created.handle = json.get("handle").getAsString();
			created.token = json.get("token").getAsString();
			write(created);
			account = created;
			Oflisentil.LOGGER.info("OfliSentil hesabi olusturuldu: {}", created.handle);
			return created;
		});
	}

	private Account readSaved() {
		if (!Files.exists(accountFile)) return null;
		try {
			Account loaded = GSON.fromJson(Files.readString(accountFile), Account.class);
			boolean valid = loaded != null && loaded.handle != null && loaded.token != null;
			return valid ? loaded : null;
		} catch (IOException | RuntimeException e) {
			Oflisentil.LOGGER.warn("Hesap dosyasi okunamadi.", e);
			return null;
		}
	}

	private void write(Account toSave) {
		try {
			Files.writeString(accountFile, GSON.toJson(toSave));
		} catch (IOException e) {
			throw new IllegalStateException("Hesap dosyasi yazilamadi", e);
		}
	}
}

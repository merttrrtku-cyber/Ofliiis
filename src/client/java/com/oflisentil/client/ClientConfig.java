package com.oflisentil.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.oflisentil.Oflisentil;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Ayar dosyasi: .minecraft/config/oflisentil.json
 * Ilk calistirmada otomatik olusturulur. Sunucu adresini buradan degistirirsin.
 */
public class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** OfliSentil sunucusunun adresi. Telefonda test ederken "localhost" ise yaramaz! */
	public String serverUrl = "http://localhost:3000";

	public static ClientConfig load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("oflisentil.json");
		try {
			if (Files.exists(file)) {
				ClientConfig loaded = GSON.fromJson(Files.readString(file), ClientConfig.class);
				if (loaded != null && loaded.serverUrl != null && !loaded.serverUrl.isBlank()) {
					return loaded;
				}
			}
			ClientConfig fresh = new ClientConfig();
			Files.writeString(file, GSON.toJson(fresh));
			return fresh;
		} catch (IOException | RuntimeException e) {
			Oflisentil.LOGGER.warn("Ayar dosyasi okunamadi, varsayilanlar kullaniliyor.", e);
			return new ClientConfig();
		}
	}
}

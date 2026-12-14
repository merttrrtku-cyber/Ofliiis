package com.oflisentil.client;

import com.oflisentil.Oflisentil;
import com.oflisentil.client.account.AccountManager;
import com.oflisentil.client.friends.FriendsManager;
import com.oflisentil.client.network.ApiClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class OflisentilClient implements ClientModInitializer {
	private static AccountManager accounts;
	private static FriendsManager friends;
	private static ClientConfig config;
	private static ApiClient api;

	public static AccountManager accounts() {
		return accounts;
	}

	public static FriendsManager friends() {
		return friends;
	}

	public static ClientConfig config() {
		return config;
	}

	public static ApiClient api() {
		return api;
	}

	@Override
	public void onInitializeClient() {
		config = ClientConfig.load();
		api = new ApiClient(config.serverUrl);
		accounts = new AccountManager(api);
		friends = new FriendsManager(api, accounts);

		// Oyun açılırken hesabı arka planda hazırla.
		String playerName = Minecraft.getInstance().getUser().getName();
		accounts.ensureRegistered(playerName).exceptionally(error -> {
			Oflisentil.LOGGER.warn("OfliSentil hesabı hazırlanamadı (sunucu kapalı olabilir): {}",
					error.getMessage());
			return null;
		});

		// Arkadaş listesini 30 saniyede bir yenile (aynı zamanda "online" bilgisi verir).
		friends.startPolling();

		// Bir dünyaya girince kimliğini sohbette göster.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
			if (client.player == null) return;
			String text = accounts.get()
					.map(a -> "[OfliSentil] Kimliğin: " + a.handle)
					.orElse("[OfliSentil] Hesap yok. Sunucuya bağlanılamadı, config/oflisentil.json dosyasını kontrol et.");
			client.player.displayClientMessage(Component.literal(text), false);
		}));
	}
}

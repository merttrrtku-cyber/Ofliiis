package com.oflisentil.client.screen;

import com.google.gson.JsonObject;
import com.oflisentil.client.OflisentilClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Gizlilik ayarları: isimle aranabilir mi, kimler mesaj atabilir, kimler davet edebilir.
 * Ayarlar sunucuda saklanır. (Mesaj ve davet özellikleri eklenince bu ayarlar geçerli olur.)
 */
public class SettingsScreen extends PanelScreen {
	private static final String[] MESSAGE_OPTIONS = {"friends", "everyone", "nobody"};
	private static final String[] INVITE_OPTIONS = {"friends", "nobody"};

	private boolean loadStarted = false;
	private boolean loaded = false;
	private boolean loadFailed = false;

	private boolean searchable = true;
	private String messages = "friends";
	private String invites = "friends";

	public SettingsScreen(Screen parent) {
		super(Component.literal("Ayarlar"), parent, 280, 210);
	}

	@Override
	protected void buildContent() {
		int centerX = this.width / 2;
		int left = panelLeft + 10;
		int fullWidth = panelW - 20;
		int y = panelTop + 28;

		if (OflisentilClient.accounts().get().isEmpty()) {
			centered("Hesap yok (sunucuya bağlanılamadı)", centerX, y + 8, RED);
			return;
		}

		if (!loadStarted) {
			loadStarted = true;
			load();
		}
		if (loadFailed) {
			centered("Ayarlar yüklenemedi.", centerX, y + 8, RED);
			return;
		}
		if (!loaded) {
			centered("Yükleniyor...", centerX, y + 8, GRAY);
			return;
		}

		text("Gizlilik", left, y - 4, GRAY);

		this.addRenderableWidget(Button.builder(
						Component.literal("İsimle aranabilir: " + (searchable ? "Açık" : "Kapalı")),
						button -> toggleSearchable())
				.bounds(left, y + 8, fullWidth, 20).build());

		this.addRenderableWidget(Button.builder(
						Component.literal("Mesaj atabilenler: " + label(messages)),
						button -> cycleMessages())
				.bounds(left, y + 34, fullWidth, 20).build());

		this.addRenderableWidget(Button.builder(
						Component.literal("Davet edebilenler: " + label(invites)),
						button -> cycleInvites())
				.bounds(left, y + 60, fullWidth, 20).build());

		text(fit("Mesaj ve davet ayarları, bu özellikler eklenince", fullWidth), left, y + 90, GRAY);
		text(fit("geçerli olacak. Şimdilik sunucuya kaydedilir.", fullWidth), left, y + 101, GRAY);
	}

	private static String label(String value) {
		return switch (value) {
			case "everyone" -> "Herkes";
			case "nobody" -> "Kimse";
			default -> "Arkadaşlar";
		};
	}

	private static String next(String[] options, String current) {
		for (int i = 0; i < options.length; i++) {
			if (options[i].equals(current)) {
				return options[(i + 1) % options.length];
			}
		}
		return options[0];
	}

	private void toggleSearchable() {
		boolean value = !searchable;
		JsonObject body = new JsonObject();
		body.addProperty("searchable", value);
		save(body, () -> searchable = value);
	}

	private void cycleMessages() {
		String value = next(MESSAGE_OPTIONS, messages);
		JsonObject body = new JsonObject();
		body.addProperty("messages", value);
		save(body, () -> messages = value);
	}

	private void cycleInvites() {
		String value = next(INVITE_OPTIONS, invites);
		JsonObject body = new JsonObject();
		body.addProperty("invites", value);
		save(body, () -> invites = value);
	}

	private String token() {
		return OflisentilClient.accounts().get().map(account -> account.token).orElse(null);
	}

	private void load() {
		String token = token();
		if (token == null) return;
		OflisentilClient.api().get("/me", token).whenComplete((json, error) ->
				Minecraft.getInstance().execute(() -> {
					if (error != null) {
						loadFailed = true;
						setStatus(errorText(error), RED);
					} else {
						searchable = !json.has("searchable") || json.get("searchable").getAsBoolean();
						messages = json.has("messages") ? json.get("messages").getAsString() : "friends";
						invites = json.has("invites") ? json.get("invites").getAsString() : "friends";
						loaded = true;
					}
					refreshIfOpen();
				}));
	}

	private void save(JsonObject body, Runnable applyLocal) {
		String token = token();
		if (token == null) return;
		OflisentilClient.api().post("/settings", body, token).whenComplete((json, error) ->
				Minecraft.getInstance().execute(() -> {
					if (error != null) {
						setStatus(errorText(error), RED);
					} else {
						applyLocal.run();
						setStatus("Kaydedildi.", GREEN);
					}
					refreshIfOpen();
				}));
	}
}

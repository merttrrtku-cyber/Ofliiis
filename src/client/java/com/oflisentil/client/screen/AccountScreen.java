package com.oflisentil.client.screen;

import com.oflisentil.client.OflisentilClient;
import com.oflisentil.client.account.AccountManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Optional;

/** Hesap ekranı: oyuncu adı, OfliSentil kimliği (kopyalanabilir) ve sunucu adresi. */
public class AccountScreen extends PanelScreen {
	public AccountScreen(Screen parent) {
		super(Component.literal("Hesap"), parent, 280, 200);
	}

	@Override
	protected void buildContent() {
		int pad = 10;
		int left = panelLeft + pad;
		int fullWidth = panelW - pad * 2;
		int y = panelTop + 26;

		String playerName = Minecraft.getInstance().getUser().getName();
		Optional<AccountManager.Account> account = OflisentilClient.accounts().get();

		text("Oyuncu adı", left, y, GRAY);
		text(playerName, left, y + 11, WHITE);

		y += 30;
		text("OfliSentil kimliği", left, y, GRAY);
		if (account.isPresent()) {
			String handle = account.get().handle;
			text(handle, left, y + 11, WHITE);
			this.addRenderableWidget(Button.builder(
							Component.literal("Kimliği kopyala").withStyle(ChatFormatting.YELLOW),
							button -> copy(handle))
					.bounds(left, y + 26, fullWidth, 20).build());
		} else {
			text("Yok (sunucuya bağlanılamadı)", left, y + 11, RED);
			this.addRenderableWidget(Button.builder(
							Component.literal("Tekrar dene").withStyle(ChatFormatting.YELLOW),
							button -> retry())
					.bounds(left, y + 26, fullWidth, 20).build());
		}

		y += 56;
		text("Sunucu", left, y, GRAY);
		text(fit(OflisentilClient.config().serverUrl, fullWidth), left, y + 11, WHITE);
	}

	private void copy(String handle) {
		Minecraft.getInstance().keyboardHandler.setClipboard(handle);
		setStatus("Kimlik kopyalandı.", GREEN);
	}

	private void retry() {
		setStatus("Bağlanılıyor...", GRAY);
		String playerName = Minecraft.getInstance().getUser().getName();
		OflisentilClient.accounts().ensureRegistered(playerName).whenComplete((account, error) ->
				Minecraft.getInstance().execute(() -> {
					if (error != null) {
						setStatus(errorText(error), RED);
					} else {
						setStatus("Hesap hazır.", GREEN);
					}
					refreshIfOpen();
				}));
	}
}

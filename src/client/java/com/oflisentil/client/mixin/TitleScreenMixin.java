package com.oflisentil.client.mixin;

import com.oflisentil.client.OflisentilClient;
import com.oflisentil.client.screen.AccountScreen;
import com.oflisentil.client.screen.FriendsScreen;
import com.oflisentil.client.screen.SettingsScreen;
import com.oflisentil.client.screen.SkinScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ana menüye OfliSentil düzenini ekler:
 * sol üstte hesap, sağda Davet / Sosyal / Fotoğraflar / Ayarlar, sol altta Skin.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	protected TitleScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void oflisentil$addMenu(CallbackInfo ci) {
		// Hesap (sol üst)
		String playerName = Minecraft.getInstance().getUser().getName();
		int accountWidth = Math.max(70, Math.min(140, this.font.width(playerName) + 24));
		this.addRenderableWidget(Button.builder(Component.literal(playerName),
						button -> Minecraft.getInstance().setScreen(new AccountScreen(this)))
				.bounds(6, 6, accountWidth, 20).build());

		// Sağ sütun: ortadaki vanilla tuşlarla çakışmayacak genişlik
		int free = this.width - (this.width / 2 + 100) - 8;
		int buttonWidth = Math.max(56, Math.min(92, free - 4));
		int x = this.width - buttonWidth - 6;
		int top = this.height / 4 + 48; // vanilla "Tek oyunculu" tuşunun hizası

		Button invite = Button.builder(Component.literal("Davet"), button -> { })
				.bounds(x, top, buttonWidth, 20).build();
		invite.active = false; // davet sistemi sonraki adımda
		this.addRenderableWidget(invite);

		this.addRenderableWidget(Button.builder(
						Component.literal("Sosyal").withStyle(ChatFormatting.YELLOW),
						button -> Minecraft.getInstance().setScreen(new FriendsScreen(this)))
				.bounds(x, top + 24, buttonWidth, 20).build());

		Button pictures = Button.builder(Component.literal("Fotoğraflar"), button -> { })
				.bounds(x, top + 48, buttonWidth, 20).build();
		pictures.active = false; // fotoğraf sistemi sonraki adımda
		this.addRenderableWidget(pictures);

		this.addRenderableWidget(Button.builder(Component.literal("Ayarlar"),
						button -> Minecraft.getInstance().setScreen(new SettingsScreen(this)))
				.bounds(x, top + 84, buttonWidth, 20).build());

		// Skin (sol alt)
		this.addRenderableWidget(Button.builder(
						Component.literal("Skin").withStyle(ChatFormatting.YELLOW),
						button -> Minecraft.getInstance().setScreen(new SkinScreen(this)))
				.bounds(6, this.height - 26, 80, 20).build());
	}

	// Sağ üstte bağlantı durumu. Bu yöntem bulunamazsa (require = 0) sadece göstergesiz devam eder.
	@Inject(method = "render", at = @At("TAIL"), require = 0)
	private void oflisentil$status(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
	                               CallbackInfo ci) {
		boolean connected = OflisentilClient.accounts() != null && OflisentilClient.accounts().get().isPresent();
		String label = connected ? "OfliSentil: bağlı" : "OfliSentil: bağlantı yok";
		int x = this.width - this.font.width(label) - 8;
		graphics.fill(x - 10, 11, x - 4, 17, connected ? 0xFF55FF55 : 0xFFFF5555);
		graphics.drawString(this.font, Component.literal(label), x, 10, 0xFFFFFFFF);
	}
}

package com.oflisentil.client.mixin;

import com.oflisentil.client.screen.FriendsScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Duraklatma menüsünün sağ tarafına "Sosyal" tuşunu ekler. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
	protected PauseScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void oflisentil$addSocialButton(CallbackInfo ci) {
		int buttonWidth = 80;
		int x = this.width - buttonWidth - 8;
		int y = this.height / 2 - 10;
		this.addRenderableWidget(Button.builder(
						Component.literal("Sosyal").withStyle(ChatFormatting.YELLOW),
						button -> Minecraft.getInstance().setScreen(new FriendsScreen(this)))
				.bounds(x, y, buttonWidth, 20).build());
	}
}

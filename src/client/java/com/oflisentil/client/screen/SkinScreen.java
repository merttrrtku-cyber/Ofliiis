package com.oflisentil.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Skin ekranı (ilk iskelet): solda skin kütüphanesi, sağda şu anki skin.
 * Skin önizlemesi ve skin yükleme bir sonraki adımda eklenecek.
 */
public class SkinScreen extends PanelScreen {
	public SkinScreen(Screen parent) {
		super(Component.literal("Skin"), parent, 300, 220);
	}

	@Override
	protected void buildContent() {
		int pad = 10;
		int left = panelLeft + pad;
		int top = panelTop + 26;
		int boxBottom = panelTop + panelH - 40;
		int boxW = (panelW - pad * 3) / 2;
		int rightX = left + boxW + pad;

		rect(left, top, left + boxW, boxBottom, BOX);
		text("Skinlerim", left + 6, top + 6, WHITE);
		text(fit("Henüz skin yok", boxW - 12), left + 6, top + 24, GRAY);

		rect(rightX, top, rightX + boxW, boxBottom, BOX);
		text("Şu anki skin", rightX + 6, top + 6, WHITE);
		text(fit(Minecraft.getInstance().getUser().getName(), boxW - 12), rightX + 6, top + 20, WHITE);
		text(fit("Önizleme yakında", boxW - 12), rightX + 6, top + 36, GRAY);

		Button add = Button.builder(Component.literal("Skin ekle"), button -> { })
				.bounds(left, panelTop + panelH - 28, 70, 20).build();
		add.active = false;
		this.addRenderableWidget(add);
	}
}

package com.oflisentil.client.screen;

import com.oflisentil.client.network.ApiClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Ortak ekran iskeleti: koyu panel, üstte sarı çizgi, beyaz başlık, altta "Geri" tuşu.
 * Hesap, Ayarlar ve Skin ekranları bunu kullanır.
 */
public abstract class PanelScreen extends Screen {
	protected static final int ACCENT = 0xFFFFCC33; // sarı
	protected static final int WHITE = 0xFFFFFFFF;
	protected static final int GRAY = 0xFF9A9A9A;
	protected static final int GREEN = 0xFF55FF55;
	protected static final int RED = 0xFFFF5555;
	protected static final int PANEL = 0xFF1E1E1E;
	protected static final int BOX = 0xFF2B2B2B;

	private record Op(boolean rect, int x, int y, int x2, int y2, int color, Component text) {}

	private final Screen parent;
	private final int maxWidth;
	private final int maxHeight;
	private final List<Op> ops = new ArrayList<>();

	protected int panelLeft;
	protected int panelTop;
	protected int panelW;
	protected int panelH;

	private volatile String status = "";
	private volatile int statusColor = GRAY;

	protected PanelScreen(Component title, Screen parent, int maxWidth, int maxHeight) {
		super(title);
		this.parent = parent;
		this.maxWidth = maxWidth;
		this.maxHeight = maxHeight;
	}

	/** Alt sınıf paneli burada doldurur (metin, kutu ve tuşlar). */
	protected abstract void buildContent();

	@Override
	protected void init() {
		ops.clear();
		panelW = Math.min(this.width - 16, maxWidth);
		panelH = Math.min(this.height - 16, maxHeight);
		panelLeft = (this.width - panelW) / 2;
		panelTop = (this.height - panelH) / 2;

		rect(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH, PANEL);
		rect(panelLeft, panelTop, panelLeft + panelW, panelTop + 3, ACCENT);
		centered(this.title.getString(), this.width / 2, panelTop + 10, WHITE);

		buildContent();

		this.addRenderableWidget(Button.builder(Component.literal("Geri"), button -> onClose())
				.bounds(this.width / 2 - 40, panelTop + panelH - 28, 80, 20).build());
	}

	// ---------- Çizim yardımcıları ----------

	protected void rect(int x, int y, int x2, int y2, int color) {
		ops.add(new Op(true, x, y, x2, y2, color, null));
	}

	protected void text(String value, int x, int y, int color) {
		ops.add(new Op(false, x, y, 0, 0, color, Component.literal(value)));
	}

	protected void centered(String value, int centerX, int y, int color) {
		String fitted = fit(value, panelW - 20);
		text(fitted, centerX - this.font.width(fitted) / 2, y, color);
	}

	protected String fit(String value, int maxPixels) {
		String result = value;
		while (result.length() > 1 && this.font.width(result) > maxPixels) {
			result = result.substring(0, result.length() - 1);
		}
		return result;
	}

	protected void setStatus(String message, int color) {
		status = message;
		statusColor = color;
	}

	/** Ekran hâlâ açıksa bileşenleri baştan kurar (veri değişince çağrılır). */
	protected void refreshIfOpen() {
		if (Minecraft.getInstance().screen == this) {
			this.rebuildWidgets();
		}
	}

	protected static String errorText(Throwable error) {
		Throwable cause = error;
		while ((cause instanceof CompletionException || cause instanceof ExecutionException)
				&& cause.getCause() != null) {
			cause = cause.getCause();
		}
		if (cause instanceof ApiClient.ApiException) {
			return cause.getMessage();
		}
		return "Sunucuya bağlanılamadı.";
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fill(0, 0, this.width, this.height, 0xC0000000);
		for (Op op : ops) {
			if (op.rect()) {
				graphics.fill(op.x(), op.y(), op.x2(), op.y2(), op.color());
			} else {
				graphics.drawString(this.font, op.text(), op.x(), op.y(), op.color());
			}
		}
		if (!status.isEmpty()) {
			graphics.drawString(this.font, Component.literal(fit(status, panelW - 20)),
					panelLeft + 10, panelTop + panelH - 42, statusColor);
		}
		super.render(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// Bilerek boş: arka planı render() kendisi çiziyor (bulanıklık olmasın).
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(parent);
	}
}

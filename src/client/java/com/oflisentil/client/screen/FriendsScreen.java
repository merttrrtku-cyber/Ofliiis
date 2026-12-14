package com.oflisentil.client.screen;

import com.oflisentil.client.OflisentilClient;
import com.oflisentil.client.friends.FriendsData;
import com.oflisentil.client.friends.FriendsManager;
import com.oflisentil.client.network.ApiClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Arkadaş listesi ekranı: Ad#1234 yazıp istek gönder, gelen istekleri kabul et,
 * online/offline arkadaşları gör. Çok arkadaş varsa sayfalara bölünür.
 */
public class FriendsScreen extends Screen {
	private static final int ACCENT = 0xFFFFCC33; // sarı
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFF9A9A9A;
	private static final int GREEN = 0xFF55FF55;
	private static final int RED = 0xFFFF5555;
	private static final int ROW_H = 22;

	private record Op(boolean rect, int x, int y, int x2, int y2, int color, Component text) {}

	private record Row(String kind, FriendsData.Friend friend, String label) {}

	private final Screen parent;
	private final List<Op> ops = new ArrayList<>();

	private String inputText = "";
	private int page = 0;
	private boolean refreshStarted = false;
	private volatile String status = "";
	private volatile int statusColor = GRAY;

	private int panelLeft;
	private int panelTop;
	private int panelW;
	private int panelH;

	public FriendsScreen(Screen parent) {
		super(Component.literal("Arkadaşlar"));
		this.parent = parent;
	}

	private static FriendsManager friends() {
		return OflisentilClient.friends();
	}

	// ---------- Yerleşim ----------

	@Override
	protected void init() {
		ops.clear();
		panelW = Math.min(this.width - 16, 280);
		panelH = Math.min(this.height - 16, 230);
		panelLeft = (this.width - panelW) / 2;
		panelTop = (this.height - panelH) / 2;

		int pad = 10;
		int right = panelLeft + panelW - pad;
		int centerX = this.width / 2;

		rect(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH, 0xFF1E1E1E);
		rect(panelLeft, panelTop, panelLeft + panelW, panelTop + 3, ACCENT);
		centered("Arkadaşlar", centerX, panelTop + 10, WHITE);

		int addW = 56;
		EditBox input = new EditBox(this.font, panelLeft + pad, panelTop + 26,
				panelW - pad * 2 - addW - 4, 20, Component.literal("Ad#1234"));
		input.setMaxLength(32);
		input.setValue(inputText);
		input.setResponder(value -> inputText = value);
		this.addRenderableWidget(input);
		this.addRenderableWidget(Button.builder(Component.literal("Ekle").withStyle(ChatFormatting.YELLOW), button -> sendRequest())
				.bounds(right - addW, panelTop + 26, addW, 20).build());

		int listTop = panelTop + 64;
		int bottomY = panelTop + panelH - 28;
		int listBottom = bottomY - 6;

		if (OflisentilClient.accounts().get().isEmpty()) {
			centered("Hesap yok (sunucuya bağlanılamadı)", centerX, listTop + 10, RED);
			centered("config/oflisentil.json adresini kontrol et", centerX, listTop + 24, GRAY);
			this.addRenderableWidget(Button.builder(Component.literal("Tekrar dene"), button -> retryAccount())
					.bounds(centerX - 50, listTop + 42, 100, 20).build());
		} else {
			buildList(listTop, listBottom, pad, right, centerX, bottomY);
		}

		this.addRenderableWidget(Button.builder(Component.literal("Geri"), button -> onClose())
				.bounds(centerX - 40, bottomY, 80, 20).build());

		if (!refreshStarted) {
			refreshStarted = true;
			refreshData();
		}
	}

	private void buildList(int listTop, int listBottom, int pad, int right, int centerX, int bottomY) {
		FriendsData data = friends().data();

		List<FriendsData.Friend> online = new ArrayList<>();
		List<FriendsData.Friend> offline = new ArrayList<>();
		for (FriendsData.Friend friend : data.friends) {
			(friend.online() ? online : offline).add(friend);
		}

		List<Row> rows = new ArrayList<>();
		addSection(rows, "incoming", "Gelen istekler", data.incoming);
		addSection(rows, "online", "Online (" + online.size() + ")", online);
		addSection(rows, "offline", "Offline (" + offline.size() + ")", offline);
		addSection(rows, "outgoing", "Gönderilen istekler", data.outgoing);

		if (rows.isEmpty()) {
			centered("Henüz arkadaşın yok.", centerX, listTop + 12, GRAY);
			centered("Yukarıya Ad#1234 yazıp Ekle'ye bas.", centerX, listTop + 26, GRAY);
			return;
		}

		int perPage = Math.max(1, (listBottom - listTop) / ROW_H);
		int pages = (rows.size() + perPage - 1) / perPage;
		page = Math.max(0, Math.min(page, pages - 1));

		for (int i = 0; i < perPage; i++) {
			int index = page * perPage + i;
			if (index >= rows.size()) break;
			Row row = rows.get(index);
			int y = listTop + i * ROW_H;
			if (row.friend() == null) {
				centered(row.label(), centerX, y + 6, GRAY);
			} else {
				buildFriendRow(row, y, pad, right);
			}
		}

		if (pages > 1) {
			Button previous = Button.builder(Component.literal("<"), button -> {
				page--;
				this.rebuildWidgets();
			}).bounds(panelLeft + pad, bottomY, 24, 20).build();
			previous.active = page > 0;
			this.addRenderableWidget(previous);

			Button next = Button.builder(Component.literal(">"), button -> {
				page++;
				this.rebuildWidgets();
			}).bounds(right - 24, bottomY, 24, 20).build();
			next.active = page < pages - 1;
			this.addRenderableWidget(next);

			text((page + 1) + "/" + pages, panelLeft + pad + 30, bottomY + 6, GRAY);
		}
	}

	private static void addSection(List<Row> rows, String kind, String title, List<FriendsData.Friend> list) {
		if (list.isEmpty()) return;
		rows.add(new Row("header", null, title));
		for (FriendsData.Friend friend : list) {
			rows.add(new Row(kind, friend, null));
		}
	}

	private void buildFriendRow(Row row, int y, int pad, int right) {
		FriendsData.Friend friend = row.friend();
		String kind = row.kind();
		int left = panelLeft + pad;

		rect(left, y, right, y + ROW_H - 2, 0xFF2B2B2B);

		boolean showDot = kind.equals("online") || kind.equals("offline");
		if (showDot) {
			rect(left + 6, y + 7, left + 12, y + 13, friend.online() ? GREEN : 0xFF666666);
		}
		int textX = left + (showDot ? 18 : 8);
		text(friend.name(), textX, y + 6, kind.equals("offline") ? GRAY : WHITE);
		text("#" + friend.tag(), textX + this.font.width(friend.name()) + 2, y + 6, 0xFF777777);

		int buttonY = y + 1;
		switch (kind) {
			case "incoming" -> {
				this.addRenderableWidget(small("+", right - 46, buttonY, 20,
						button -> run(friends().accept(friend.handle()), friend.name() + " eklendi.")));
				this.addRenderableWidget(small("x", right - 24, buttonY, 20,
						button -> run(friends().remove(friend.handle()), "İstek reddedildi.")));
			}
			case "outgoing" -> this.addRenderableWidget(small("İptal", right - 44, buttonY, 42,
					button -> run(friends().remove(friend.handle()), "İstek iptal edildi.")));
			default -> this.addRenderableWidget(small("Sil", right - 34, buttonY, 32,
					button -> run(friends().remove(friend.handle()), friend.name() + " silindi.")));
		}
	}

	private Button small(String label, int x, int y, int width, Button.OnPress action) {
		return Button.builder(Component.literal(label), action).bounds(x, y, width, ROW_H - 4).build();
	}

	// ---------- İşlemler ----------

	private void sendRequest() {
		String handle = inputText.trim();
		if (!handle.matches("[A-Za-z0-9_]{3,16}#[0-9]{4}")) {
			setStatus("Şu biçimde yaz: Ad#1234", RED);
			return;
		}
		inputText = "";
		run(friends().request(handle), "İstek gönderildi: " + handle);
	}

	/** Bir sunucu işlemini bekler, sonucu durum satırında gösterir ve listeyi yeniler. */
	private void run(CompletableFuture<Void> task, String okMessage) {
		task.whenComplete((ignored, error) -> Minecraft.getInstance().execute(() -> {
			if (error != null) {
				setStatus(errorText(error), RED);
			} else {
				setStatus(okMessage, GREEN);
			}
			if (Minecraft.getInstance().screen == this) this.rebuildWidgets();
		}));
	}

	private void refreshData() {
		friends().refresh().whenComplete((ignored, error) -> Minecraft.getInstance().execute(() -> {
			if (error != null) setStatus(errorText(error), RED);
			if (Minecraft.getInstance().screen == this) this.rebuildWidgets();
		}));
	}

	private void retryAccount() {
		String playerName = Minecraft.getInstance().getUser().getName();
		OflisentilClient.accounts().ensureRegistered(playerName).whenComplete((account, error) ->
				Minecraft.getInstance().execute(() -> {
					if (error != null) {
						setStatus(errorText(error), RED);
						if (Minecraft.getInstance().screen == this) this.rebuildWidgets();
					} else {
						setStatus("Hesap hazır: " + account.handle, GREEN);
						refreshData();
					}
				}));
	}

	private static String errorText(Throwable error) {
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

	private void setStatus(String message, int color) {
		status = message;
		statusColor = color;
	}

	// ---------- Çizim ----------

	private void rect(int x, int y, int x2, int y2, int color) {
		ops.add(new Op(true, x, y, x2, y2, color, null));
	}

	private void text(String value, int x, int y, int color) {
		ops.add(new Op(false, x, y, 0, 0, color, Component.literal(value)));
	}

	private void centered(String value, int centerX, int y, int color) {
		String fitted = fit(value, panelW - 20);
		text(fitted, centerX - this.font.width(fitted) / 2, y, color);
	}

	private String fit(String value, int maxWidth) {
		String result = value;
		while (result.length() > 1 && this.font.width(result) > maxWidth) {
			result = result.substring(0, result.length() - 1);
		}
		return result;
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

		boolean hasStatus = !status.isEmpty();
		String message = hasStatus ? status : "Arkadaş eklemek için Ad#1234 yaz";
		graphics.drawString(this.font, Component.literal(fit(message, panelW - 20)),
				panelLeft + 10, panelTop + 50, hasStatus ? statusColor : GRAY);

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

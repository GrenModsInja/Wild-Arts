package wildarts.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.Util;
import wildarts.move.Bonus;
import wildarts.move.Combo;
import wildarts.move.Matchup;

/** Words that pop up under the crosshair when a move hits: a big one for combos, and small ones for matchups and lucky effects. */
class CalloutHud implements HudRenderCallback {
	private static final int SHOW_TIME = 1300;
	private static final int POP_TIME = 120;

	private static Component combo = Component.empty();
	private static int comboColor;
	private static long comboAt = -SHOW_TIME;
	private static Component matchup = Component.empty();
	private static int matchupColor;
	private static long matchupAt = -SHOW_TIME;
	private static Component bonus = Component.empty();
	private static int bonusColor;
	private static long bonusAt = -SHOW_TIME;

	/** The ID of a combo, matchup or lucky effect, from the server. */
	static void show(String id) {
		Combo found = Combo.get(id);
		if (found != null) {
			combo = found.displayName().copy().append("!");
			comboColor = found.color();
			comboAt = Util.getMillis();
			return;
		}
		for (Bonus kind : Bonus.values()) {
			if (kind.id().equals(id)) {
				bonus = Component.translatable("callout.wildarts." + id);
				bonusColor = kind.color();
				bonusAt = Util.getMillis();
			}
		}
		for (Matchup kind : Matchup.values()) {
			if (kind.id().equals(id)) {
				matchup = Component.translatable("callout.wildarts." + id);
				matchupColor = kind.color();
				matchupAt = Util.getMillis();
			}
		}
	}

	@Override
	public void onHudRender(GuiGraphics graphics, DeltaTracker time) {
		if (Minecraft.getInstance().options.hideGui) {
			return;
		}
		draw(graphics, matchup, matchupColor, matchupAt, 14, 1);
		draw(graphics, combo, comboColor, comboAt, 32, 2);
		draw(graphics, bonus, bonusColor, bonusAt, 50, 1);
	}

	private static void draw(GuiGraphics graphics, Component text, int color, long since, int below, float size) {
		long age = Util.getMillis() - since;
		if (age >= SHOW_TIME) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		// Lands a little too big and settles, then fades out.
		float scale = size * (1 + 0.8F * Math.max(0, 1 - age / (float) POP_TIME));
		int alpha = Math.clamp((SHOW_TIME - age) * 255 / 400, 8, 255);
		graphics.pose().pushPose();
		graphics.pose().translate(graphics.guiWidth() / 2F, graphics.guiHeight() / 2F + below, 0);
		graphics.pose().scale(scale, scale, 1);
		SlantedButton.lean(graphics, 0);
		int half = font.width(text) / 2;
		if (size > 1) {
			graphics.fill(-half - 6, -6, half + 6, 6, ARGB32.color(alpha * 3 / 5, 0x101018));
			graphics.fill(-half - 6, 6, half + 6, 7, ARGB32.color(alpha, color));
		}
		graphics.drawString(font, text, -half, -4, ARGB32.color(alpha, color));
		graphics.pose().popPose();
	}
}

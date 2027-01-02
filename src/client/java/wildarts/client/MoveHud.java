package wildarts.client;

import net.minecraft.Util;
import net.minecraft.util.FastColor.ARGB32;
import wildarts.move.Matchup;
import wildarts.move.Combo;
import wildarts.WildArts;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.move.Move;
import wildarts.move.Moves;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Shows the four equipped moves on the right side of the screen, with their cooldowns. */
public class MoveHud implements HudRenderCallback {
	private static final int BOX = 20;
	private static final int GAP = 2;
	private static final int MARGIN = 4;
	/** Darkens the picture of a move the server turned off. */
	static final int TURNED_OFF = 0xFF55555F;

	@Override
	public void onHudRender(GuiGraphics graphics, DeltaTracker time) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || player.isSpectator() || minecraft.options.hideGui || minecraft.getDebugOverlay().showDebugScreen()) {
			return;
		}
		PlayerMoves moves = PlayerData.moves(player);
		if (moves.learned().isEmpty()) {
			return;
		}

		int x = graphics.guiWidth() - BOX - MARGIN;
		int top = (graphics.guiHeight() - PlayerMoves.SLOT_COUNT * (BOX + GAP)) / 2;
		for (int slot = 0; slot < PlayerMoves.SLOT_COUNT; slot++) {
			Move move = Moves.get(moves.slots().get(slot));
			drawSlot(graphics, minecraft.font, player, move, x, top + slot * (BOX + GAP),
				slot == WildArtsClient.selectedSlot);
		}
	}

	private static void drawSlot(
		GuiGraphics graphics, Font font, LocalPlayer player, Move move, int x, int y, boolean selected) {
		graphics.fill(x, y, x + BOX, y + BOX, 0x90000000);
		if (move != null && !move.enabled()) {
			drawIcon(graphics, move, x + 2, y + 2, TURNED_OFF);
			if (selected) {
				Component off = Component.translatable("hint.wildarts.turned_off");
				graphics.drawString(font, move.displayName(), x - 5 - font.width(move.displayName()), y + 1, 0xFF9090A0);
				graphics.drawString(font, off, x - 5 - font.width(off), y + 11, 0xFFFF7070);
			}
		} else if (move != null) {
			drawIcon(graphics, move, x + 2, y + 2, 0xFFFFFFFF);
			int left = PlayerData.cooldownLeft(player, move);
			int level = PlayerData.moves(player).level(move.id());
			if (left > 0) {
				int height = Math.min(BOX, Math.ceilDiv(BOX * left, move.cooldownTicks(level)));
				graphics.fill(x, y + BOX - height, x + BOX, y + BOX, 0xA0000000);
				graphics.drawCenteredString(font, Integer.toString(Math.ceilDiv(left, 20)), x + BOX / 2, y + 6, 0xFFFFFFFF);
			}
			drawHints(graphics, font, move, x, y, selected, left == 0);
		}
		graphics.renderOutline(x, y, BOX, BOX, selected ? 0xFFFFFFFF : 0x60FFFFFF);
	}

	/** The selected move's name, and how each move would do against the mob the player is aiming at. */
	private static void drawHints(GuiGraphics graphics, Font font, Move move, int x, int y, boolean selected, boolean ready) {
		Combo combo = ready ? AimHints.combo(move) : null;
		Matchup matchup = AimHints.matchup(move);
		Component hint = null;
		int hintColor = matchup.color();
		if (combo != null) {
			// Pulses, so it stands out even on a move that isn't selected.
			int glow = (int) (150 + 105 * Math.sin(Util.getMillis() / 90.0));
			graphics.renderOutline(x - 1, y - 1, BOX + 2, BOX + 2, ARGB32.color(glow, 0xFFE066));
			graphics.renderOutline(x - 2, y - 2, BOX + 4, BOX + 4, ARGB32.color(glow / 2, 0xFFE066));
			hint = Component.translatable("hint.wildarts.combo", combo.displayName());
			hintColor = 0xFFE066;
		} else if (matchup != Matchup.NORMAL) {
			hint = Component.translatable("hint.wildarts." + matchup.id());
		}
		if (matchup != Matchup.NORMAL) {
			graphics.drawString(font, matchup == Matchup.STRONG ? "\u25B2" : "\u25BC", x + BOX - 7, y + BOX - 8, 0xFF000000 | matchup.color());
		}
		int right = x - 5;
		if (selected) {
			Component name = move.displayName();
			graphics.drawString(font, name, right - font.width(name), hint == null ? y + 6 : y + 1, 0xFF000000 | move.color());
		}
		// Other moves only speak up for a combo, to keep the screen calm.
		if (hint != null && (selected || combo != null)) {
			graphics.drawString(font, hint, right - font.width(hint), selected ? y + 11 : y + 6, 0xFF000000 | hintColor);
		}
	}

	/** Draws a move's 16 by 16 picture, tinted with a color. White leaves it as it is. */
	static void drawIcon(GuiGraphics graphics, Move move, int x, int y, int tint) {
		RenderSystem.enableBlend();
		graphics.setColor(ARGB32.red(tint) / 255F, ARGB32.green(tint) / 255F, ARGB32.blue(tint) / 255F, ARGB32.alpha(tint) / 255F);
		graphics.blit(WildArts.id("textures/gui/move/" + move.id() + ".png"),
			x, y, 0, 0, 16, 16, 16, 16);
		graphics.setColor(1, 1, 1, 1);
	}
}

package wildarts.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.Util;
import wildarts.move.Move;

/** One of the four slots at the bottom of the move menu. It flashes when its move changes. */
class SlotButton extends SlantedButton {
	private static final int FLASH_TIME = 400;

	private final MoveScreen screen;
	private final int slot;
	private Move move;
	private long flashedAt = -FLASH_TIME;

	SlotButton(MoveScreen screen, int slot, Move move, int x, int y, int width, int height, OnPress onPress) {
		super(x, y, width, height, Component.empty(), onPress);
		this.screen = screen;
		this.slot = slot;
		setMove(move);
	}

	/** Changes the move without flashing. */
	private void setMove(Move move) {
		this.move = move;
		setMessage(Component.translatable("screen.wildarts.slot", slot + 1, name()));
	}

	void update(Move newMove) {
		if (newMove != move) {
			setMove(newMove);
			if (newMove != null) {
				flashedAt = Util.getMillis();
			}
		}
	}

	private Component name() {
		return move == null ? Component.translatable("screen.wildarts.empty") : move.displayName();
	}

	@Override
	protected void draw(GuiGraphics graphics) {
		boolean selected = screen.selectedSlot() == slot;
		animate(selected || isHighlighted());
		float flash = Math.clamp(1 - (Util.getMillis() - flashedAt) / (float) FLASH_TIME, 0, 1);
		int color = move == null || !move.enabled() ? 0x5A5A70 : move.color();
		int x = getX();
		int y = getY();
		Font font = Minecraft.getInstance().font;

		graphics.pose().pushPose();
		graphics.pose().translate(0, -3 * forward, 0);
		graphics.pose().pushPose();
		lean(graphics, y + getHeight() / 2F);
		graphics.fill(x + 2, y + 3, getRight() + 2, getBottom() + 3, 0x70000000);
		graphics.fillGradient(x, y, getRight(), getBottom(), MoveCard.shade(color, 0.22F), MoveCard.shade(color, 0.42F));
		graphics.fill(x, y, x + 3, getBottom(), MoveCard.shade(color, 1));
		graphics.renderOutline(x, y, getWidth(), getHeight(), selected ? 0xFFFFE066 : isHighlighted() ? 0xFFFFFFFF : MoveCard.shade(color, 0.8F));
		if (selected) {
			graphics.renderOutline(x - 1, y - 1, getWidth() + 2, getHeight() + 2, 0xFFFFE066);
		}
		graphics.pose().popPose();

		int textX = x + 8;
		if (move != null) {
			MoveHud.drawIcon(graphics, move, x + 6, y + (getHeight() - 16) / 2, move.enabled() ? 0xFFFFFFFF : MoveHud.TURNED_OFF);
			textX = x + 25;
		}
		List<FormattedCharSequence> lines = font.split(name(), getRight() - textX - 1);
		int count = Math.min(2, lines.size());
		for (int i = 0; i < count; i++) {
			graphics.drawString(font, lines.get(i), textX, y + getHeight() / 2 - count * 5 + 1 + i * 10,
				move == null || !move.enabled() ? 0xFF9090A0 : 0xFFFFFFFF);
		}

		// The flash covers everything, and a ring spreads out from it.
		if (flash > 0) {
			int spread = Math.round((1 - flash) * 10);
			graphics.pose().pushPose();
			// In front of the text, which Minecraft draws a little closer than everything else.
			graphics.pose().translate(0, 0, 1);
			lean(graphics, y + getHeight() / 2F);
			graphics.fill(x, y, getRight(), getBottom(), ARGB32.color(Math.round(230 * flash), 0xFFFFFF));
			graphics.renderOutline(x - spread, y - spread, getWidth() + 2 * spread, getHeight() + 2 * spread,
				ARGB32.color(Math.round(255 * flash), color));
			graphics.pose().popPose();
		}
		graphics.pose().popPose();
	}
}

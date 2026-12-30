package wildarts.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import wildarts.move.Move;

/** One move in the menu. A move the player has not learned is a dark shape with a hint about its scroll. */
class MoveCard extends SlantedButton {
	private static final int NAME_HEIGHT = 26;
	private static final int ENTER_TIME = 260;

	final Move move;
	final boolean learned;
	/** Learned, and not turned off by the server. */
	final boolean available;
	private final MoveScreen screen;
	private final int index;

	MoveCard(MoveScreen screen, Move move, boolean learned, int index, int y, int width, int height, OnPress onPress) {
		super(0, y, width, height, learned ? move.displayName() : Component.translatable("screen.wildarts.unknown"), onPress);
		this.screen = screen;
		this.move = move;
		this.learned = learned;
		this.available = learned && move.enabled();
		this.index = index;
	}

	/** What the panel below the cards says about this move. */
	Component details() {
		return learned ? move.chance() == 0 ? move.description()
			: move.description().copy().append(" ").append(move.chanceText()).append(".") : Component.translatable("move.wildarts." + move.id() + ".hint");
	}

	/** Cards stay readable when they can't be equipped, but they stop acting like buttons. */
	private boolean usable() {
		return available && !screen.locked();
	}

	@Override
	public void onPress(InputWithModifiers input) {
		if (usable()) {
			super.onPress(input);
		}
	}

	@Override
	public void playDownSound(SoundManager sounds) {
		if (usable()) {
			super.playDownSound(sounds);
		}
	}

	@Override
	protected void handleCursor(GuiGraphicsExtractor graphics) {
		if (usable()) {
			super.handleCursor(graphics);
		}
	}

	/** Cards scrolled out of view can't be pointed at. */
	@Override
	protected boolean areCoordinatesInRectangle(double x, double y) {
		return screen.inCardArea(x) && super.areCoordinatesInRectangle(x, y);
	}

	@Override
	public void setFocused(boolean focused) {
		super.setFocused(focused);
		if (focused && Minecraft.getInstance().getLastInputType().isKeyboard()) {
			screen.scrollTo(index);
		}
	}

	@Override
	public void updateWidgetNarration(NarrationElementOutput output) {
		super.updateWidgetNarration(output);
		output.add(NarratedElementType.HINT, details());
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics) {
		animate(isHighlighted());
		// The cards fly in from the right, one after another.
		float entered = Math.clamp((Util.getMillis() - screen.openedAt() - index * 45F) / ENTER_TIME, 0, 1);
		float away = (float) Math.pow(1 - entered, 3);
		if (entered == 0) {
			return;
		}
		int color = available ? move.color() : 0x5A5A70;
		int x = getX();
		int y = getY();
		int right = getRight();
		int bottom = getBottom();

		screen.clipCards(graphics);
		graphics.pose().pushMatrix();
		graphics.pose().translate(away * 160, -7 * forward);
		graphics.pose().pushMatrix();
		lean(graphics, y + getHeight() / 2F);
		// A glow that gets wider as the card comes forward.
		for (int i = 1; i <= 4; i++) {
			int size = Math.round(i * forward);
			graphics.fill(x - size, y - size, right + size, bottom + size, ARGB.color(Math.round(38 * forward), color));
		}
		graphics.fill(x + 3, y + 4, right + 3, bottom + 4, 0x70000000);
		graphics.fillGradient(x, y, right, bottom, shade(color, 0.16F + 0.1F * forward), shade(color, available ? 0.62F + 0.2F * forward : 0.3F));
		if (available) {
			drawSpeedLines(graphics, color);
		}
		graphics.fill(x, bottom - NAME_HEIGHT, right, bottom, 0xD0101018);
		graphics.fill(x, bottom - NAME_HEIGHT, right, bottom - NAME_HEIGHT + 1, shade(color, 1));
		graphics.outline(x, y, getWidth(), getHeight(), ARGB.srgbLerp(forward, shade(color, 0.9F), 0xFFFFFFFF));
		graphics.pose().popMatrix();

		drawArt(graphics);
		drawName(graphics);
		if (learned) {
			drawStars(graphics);
		}
		if (learned && screen.isPartner(move)) {
			drawComboTag(graphics);
		}
		int slot = screen.slotOf(move);
		if (slot >= 0) {
			drawBadge(graphics, slot);
		}
		graphics.pose().popMatrix();
		graphics.disableScissor();
	}

	/** Streaks that rush upward, faster while the card is forward. */
	private void drawSpeedLines(GuiGraphicsExtractor graphics, int color) {
		int top = getY() + 1;
		int bottom = getBottom() - NAME_HEIGHT;
		int space = bottom - top;
		for (int i = 0; i < 9; i++) {
			int length = space / 4 + i * 37 % (space / 3);
			int travel = space + length;
			float speed = 0.02F + i % 3 * 0.012F;
			int start = bottom - (int) ((Util.getMillis() % 1_000_000 * speed + i * 53) % travel);
			int lineX = getX() + 3 + i * 29 % (getWidth() - 6);
			int from = Math.max(top, start);
			int to = Math.min(bottom, start + length);
			if (from < to) {
				graphics.fill(lineX, from, lineX + 1 + i % 2, to, ARGB.color(Math.round(45 + 70 * forward), color));
			}
		}
	}

	private void drawArt(GuiGraphicsExtractor graphics) {
		int space = getHeight() - NAME_HEIGHT - 8;
		float size = Math.min(getWidth() - 10, space - 14) / 16F * (1 + 0.1F * forward);
		graphics.pose().pushMatrix();
		graphics.pose().translate(getX() + getWidth() / 2F + SLANT * NAME_HEIGHT / 2, getY() + space / 2F);
		graphics.pose().scale(size, size);
		if (learned) {
			graphics.pose().translate(0.7F, 0.7F);
			MoveHud.drawIcon(graphics, move, -8, -8, 0x90000000);
			graphics.pose().translate(-0.7F, -0.7F);
			MoveHud.drawIcon(graphics, move, -8, -8, available ? 0xFFFFFFFF : MoveHud.TURNED_OFF);
		} else {
			MoveHud.drawIcon(graphics, move, -8, -8, 0xFF000000);
		}
		graphics.pose().popMatrix();
	}

	private void drawName(GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		List<FormattedCharSequence> lines = font.split(getMessage(), getWidth() - 9);
		int count = Math.min(2, lines.size());
		// The card leans, so the middle of its lower part is further left.
		int middle = getX() + getWidth() / 2 - Math.round(SLANT * (getHeight() - NAME_HEIGHT) / 2);
		int y = getBottom() - NAME_HEIGHT / 2 + 1 - count * 5;
		for (int i = 0; i < count; i++) {
			graphics.centeredText(font, lines.get(i), middle, y + i * 10,
				available ? 0xFFFFFFFF : 0xFF9090A0);
		}
	}

	/** Marks the moves that make a combo with the card the player is pointing at. */
	private void drawComboTag(GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		Component label = Component.translatable("screen.wildarts.combo_tag");
		int half = font.width(label) / 2 + 3;
		int middle = getX() + getWidth() / 2 + Math.round(SLANT * getHeight() / 2);
		graphics.fill(middle - half - 1, getY() - 7, middle + half + 1, getY() + 6, 0xFF101018);
		graphics.fill(middle - half, getY() - 6, middle + half, getY() + 5, 0xFFFFFFFF);
		graphics.text(font, label, middle - half + 3, getY() - 4, 0xFF101018, false);
	}

	/** A row of stars across the line above the name. */
	private void drawStars(GuiGraphicsExtractor graphics) {
		Font font = Minecraft.getInstance().font;
		String stars = Move.stars(screen.levelOf(move));
		int y = getBottom() - NAME_HEIGHT - 10;
		int x = getX() + (getWidth() - font.width(stars)) / 2 - Math.round(SLANT * (getHeight() / 2F - NAME_HEIGHT - 5));
		graphics.text(font, stars, x, y, 0xFFFFE066);
	}

	/** Shows which slot the move is in. */
	private void drawBadge(GuiGraphicsExtractor graphics, int slot) {
		int x = getX() + Math.round(SLANT * getHeight() / 2) - 3;
		int y = getY() - 4;
		graphics.fill(x, y, x + 13, y + 13, 0xFF101018);
		graphics.fill(x + 1, y + 1, x + 12, y + 12, 0xFFFFE066);
		graphics.text(Minecraft.getInstance().font, Integer.toString(slot + 1), x + 4, y + 3, 0xFF101018, false);
	}

	/** A solid version of a move's color, from 0 for black to 1 for the color itself. */
	static int shade(int color, float amount) {
		return ARGB.scaleRGB(0xFF000000 | color, amount);
	}
}

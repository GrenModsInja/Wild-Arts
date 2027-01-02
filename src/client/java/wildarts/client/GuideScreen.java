package wildarts.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.FormattedCharSequence;
import wildarts.move.Combo;
import wildarts.move.Matchup;
import wildarts.move.Move;
import wildarts.move.Moves;

/** Two pages that explain the combos, and which mobs each move is strong or weak against. */
public class GuideScreen extends Screen {
	private static final int TOP = 28;
	private static final int BOTTOM = 28;
	/** Between two rows. */
	private static final int GAP = 2;
	private static final int LINE = 9;

	private final Screen parent;
	private boolean matchups;

	public GuideScreen(Screen parent) {
		super(Component.translatable("screen.wildarts.guide"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		addRenderableWidget(new SlantedButton(width / 2 - 104, height - 24, 100, 18,
			Component.translatable(matchups ? "screen.wildarts.combos" : "screen.wildarts.matchups"), pressed -> {
				matchups = !matchups;
				rebuildWidgets();
			}));
		addRenderableWidget(new SlantedButton(width / 2 + 4, height - 24, 100, 18,
			CommonComponents.GUI_BACK, pressed -> onClose()));
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		super.renderBackground(graphics, mouseX, mouseY, partialTicks);
		graphics.fillGradient(0, 0, width, height, 0xB0080812, 0xD0080812);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		super.render(graphics, mouseX, mouseY, partialTicks);
		MoveScreen.drawTitle(graphics, font, Component.translatable(
			matchups ? "screen.wildarts.matchups" : "screen.wildarts.combos"));
		if (matchups) {
			drawMatchups(graphics);
		} else {
			drawCombos(graphics);
		}
	}

	private void drawCombos(GuiGraphics graphics) {
		List<Combo> combos = Combo.ALL.stream().filter(Combo::enabled).toList();
		if (combos.isEmpty()) {
			drawAllOff(graphics);
			return;
		}
		int row = Math.min(48, (height - TOP - BOTTOM) / combos.size());
		for (int i = 0; i < combos.size(); i++) {
			Combo combo = combos.get(i);
			int y = top(row, combos.size()) + i * row;
			panel(graphics, y, row, combo.color());
			int middle = y + (row - GAP) / 2;
			MoveHud.drawIcon(graphics, combo.first(), left() + 10, middle - 8, 0xFFFFFFFF);
			graphics.drawString(font, "+", left() + 31, middle - 4, 0xFFFFFFFF);
			MoveHud.drawIcon(graphics, combo.second(), left() + 42, middle - 8, 0xFFFFFFFF);
			text(graphics, combo.displayName(), combo.description(), left() + 68, middle, combo.color());
		}
	}

	/** Instead of an empty page. */
	private void drawAllOff(GuiGraphics graphics) {
		graphics.drawCenteredString(font, Component.translatable("screen.wildarts.all_off"), width / 2, height / 2 - 4, 0xFFC8C8D8);
	}

	private void text(GuiGraphics graphics, Component name, Component description, int x, int middle, int color) {
		List<FormattedCharSequence> lines = font.split(description, left() + panelWidth() - x - 8);
		int y = middle - (lines.size() + 1) * LINE / 2;
		graphics.drawString(font, name, x, y, 0xFF000000 | color);
		for (FormattedCharSequence line : lines) {
			y += LINE;
			graphics.drawString(font, line, x, y, 0xFFE0E0EC);
		}
	}

	private void drawMatchups(GuiGraphics graphics) {
		List<Move> moves = Moves.all().stream().filter(move -> move.hurts() && move.enabled()).toList();
		if (moves.isEmpty()) {
			drawAllOff(graphics);
			return;
		}
		int row = Math.min(40, (height - TOP - BOTTOM) / moves.size());
		for (int i = 0; i < moves.size(); i++) {
			Move move = moves.get(i);
			int y = top(row, moves.size()) + i * row;
			panel(graphics, y, row, move.color());
			int middle = y + (row - GAP) / 2;
			MoveHud.drawIcon(graphics, move, left() + 10, middle - 8, 0xFFFFFFFF);
			line(graphics, "\u25B2 ", move.goodAgainst(), middle - 10, Matchup.STRONG);
			line(graphics, "\u25BC ", move.badAgainst(), middle + 2, Matchup.RESISTED);
		}
	}

	private void line(GuiGraphics graphics, String arrow, Component mobs, int y, Matchup matchup) {
		graphics.drawString(font, Component.literal(arrow).append(Component.translatable("hint.wildarts." + matchup.id())).append(": ").append(mobs), left() + 34, y, 0xFF000000 | matchup.color());
	}

	private void panel(GuiGraphics graphics, int y, int row, int color) {
		graphics.pose().pushPose();
		SlantedButton.lean(graphics, y + (row - GAP) / 2F);
		graphics.fillGradient(left(), y, left() + panelWidth(), y + row - GAP, MoveCard.shade(color, 0.2F), MoveCard.shade(color, 0.32F));
		graphics.fill(left(), y, left() + 3, y + row - GAP, MoveCard.shade(color, 1));
		graphics.renderOutline(left(), y, panelWidth(), row - GAP, ARGB32.color(150, color));
		graphics.pose().popPose();
	}

	private int top(int row, int rows) {
		return TOP + (height - TOP - BOTTOM - row * rows) / 2;
	}

	private int panelWidth() {
		return Math.min(400, width - 16);
	}

	private int left() {
		return (width - panelWidth()) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

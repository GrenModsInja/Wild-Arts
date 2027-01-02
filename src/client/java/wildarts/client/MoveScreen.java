package wildarts.client;

import wildarts.move.Combo;
import net.minecraft.client.gui.Font;
import wildarts.ServerSettings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.Util;
import wildarts.MoveNetworking.EquipMove;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.move.Move;
import wildarts.move.Moves;

/** Pick a slot at the bottom, then pick a card to put that move in it. */
public class MoveScreen extends Screen {
	private static final int CARD_GAP = 8;
	private static final int SLOT_GAP = 4;
	private static final int CARD_TOP = 36;
	/** Space below the cards for the description, slots and buttons. */
	private static final int BELOW_CARDS = 124;
	private static final int ARROW_SPACE = 24;
	/** From one bottom button to the next. Four of them fit in the smallest window. */
	private static final int BUTTON_STEP = 78;

	private final List<MoveCard> cards = new ArrayList<>();
	private final List<SlotButton> slots = new ArrayList<>();
	private int slot = WildArtsClient.selectedSlot;
	private PlayerMoves shown = PlayerMoves.NONE;
	private boolean locked;
	private long openedAt;

	private int cardWidth;
	private int cardHeight;
	/** How far the cards are scrolled now, and where they are gliding to. */
	private float scroll;
	private float scrollTarget;
	private long lastFrame;
	private SlantedButton left;
	private SlantedButton right;

	public MoveScreen() {
		super(Component.translatable("screen.wildarts.title"));
	}

	@Override
	protected void init() {
		if (openedAt == 0) {
			openedAt = Util.getMillis();
		}
		shown = PlayerData.moves(minecraft.player);
		locked = PlayerData.inCombat(minecraft.player);
		cards.clear();
		slots.clear();

		cardHeight = Math.clamp(height - CARD_TOP - BELOW_CARDS, 70, 150);
		cardWidth = Math.clamp(cardHeight * 5 / 9, 56, 76);
		// Learned moves come first. A move that is turned off is only shown to players who learned it, since nobody else can get it.
		List<Move> moves = Moves.all().stream().filter(move -> move.enabled() || shown.knows(move.id()))
			.sorted(Comparator.comparing((Move move) -> !shown.knows(move.id()))).toList();
		for (Move move : moves) {
			cards.add(addRenderableWidget(new MoveCard(this, move, shown.knows(move.id()), cards.size(),
				cardTop(), cardWidth, cardHeight, pressed -> equip(move.id()))));
		}
		left = addRenderableWidget(new SlantedButton(4, cardTop() + cardHeight / 2 - 12, 14, 24,
			Component.literal("<"), pressed -> scrollBy(-1)));
		right = addRenderableWidget(new SlantedButton(width - 18, cardTop() + cardHeight / 2 - 12, 14, 24,
			Component.literal(">"), pressed -> scrollBy(1)));

		int slotWidth = Math.min(110, (width - 12) / PlayerMoves.SLOT_COUNT - SLOT_GAP);
		int slotsLeft = (width - PlayerMoves.SLOT_COUNT * (slotWidth + SLOT_GAP) + SLOT_GAP) / 2;
		for (int i = 0; i < PlayerMoves.SLOT_COUNT; i++) {
			int index = i;
			slots.add(addRenderableWidget(new SlotButton(this, i, Moves.get(shown.slots().get(i)),
				slotsLeft + i * (slotWidth + SLOT_GAP), height - 62, slotWidth, 28, pressed -> slot = index)));
		}

		int buttonsLeft = (width - 4 * BUTTON_STEP + 6) / 2;
		addRenderableWidget(new SlantedButton(buttonsLeft, height - 24, BUTTON_STEP - 6, 18,
			Component.translatable("screen.wildarts.clear"), pressed -> equip(PlayerMoves.EMPTY_SLOT))).active = !locked;
		addRenderableWidget(new SlantedButton(buttonsLeft + BUTTON_STEP, height - 24, BUTTON_STEP - 6, 18,
			Component.translatable("screen.wildarts.guide"), pressed -> minecraft.setScreen(new GuideScreen(this))));
		addRenderableWidget(new SlantedButton(buttonsLeft + 2 * BUTTON_STEP, height - 24, BUTTON_STEP - 6, 18,
			Component.translatable("screen.wildarts.effects"), pressed -> minecraft.setScreen(new EffectsScreen(this))));
		addRenderableWidget(new SlantedButton(buttonsLeft + 3 * BUTTON_STEP, height - 24, BUTTON_STEP - 6, 18,
			CommonComponents.GUI_DONE, pressed -> onClose()));
		scrollTarget = Math.clamp(scrollTarget, 0, maxScroll());
		scroll = scrollTarget;
		placeCards();
	}

	private void equip(String move) {
		if (ClientPlayNetworking.canSend(EquipMove.TYPE)) {
			ClientPlayNetworking.send(new EquipMove(slot, move));
		}
	}

	/** The server decides what is equipped, so update when its answer arrives. */
	@Override
	public void tick() {
		PlayerMoves moves = PlayerData.moves(minecraft.player);
		boolean inCombat = PlayerData.inCombat(minecraft.player);
		if (!shown.learned().equals(moves.learned()) || locked != inCombat) {
			rebuildWidgets();
		} else if (!shown.equals(moves)) {
			shown = moves;
			for (int i = 0; i < slots.size(); i++) {
				slots.get(i).update(Moves.get(moves.slots().get(i)));
			}
		}
	}

	// Scrolling, for when there are more cards than fit.

	private int cardTop() {
		return CARD_TOP + Math.max(0, (height - CARD_TOP - BELOW_CARDS - cardHeight) / 2);
	}

	private int cardStep() {
		return cardWidth + CARD_GAP;
	}

	private int cardsWidth() {
		return cards.size() * cardStep() - CARD_GAP;
	}

	private boolean scrolls() {
		return cardsWidth() > width - 24;
	}

	private int maxScroll() {
		return scrolls() ? cardsWidth() - (width - 2 * ARROW_SPACE - 16) : 0;
	}

	private void scrollBy(int count) {
		scrollTarget = Math.clamp(scrollTarget + count * cardStep(), 0, maxScroll());
	}

	/** Brings a card into view for players using the keyboard. */
	void scrollTo(int index) {
		int visible = width - 2 * ARROW_SPACE - 16;
		int start = index * cardStep();
		scrollTarget = Math.clamp(Math.clamp(scrollTarget, Math.min(start + cardWidth - visible, start), start), 0, maxScroll());
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrolls()) {
			scrollBy(scrollX + scrollY > 0 ? -1 : 1);
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	private void placeCards() {
		int start = scrolls() ? ARROW_SPACE + 8 : (width - cardsWidth()) / 2;
		for (int i = 0; i < cards.size(); i++) {
			cards.get(i).setX(start + i * cardStep() - Math.round(scroll));
		}
		left.visible = scrolls() && scrollTarget > 0;
		right.visible = scrolls() && scrollTarget < maxScroll();
	}

	boolean inCardArea(double x) {
		return !scrolls() || x >= ARROW_SPACE && x < width - ARROW_SPACE;
	}

	void clipCards(GuiGraphics graphics) {
		int edge = scrolls() ? ARROW_SPACE : 0;
		graphics.enableScissor(edge, 0, width - edge, height);
	}

	// What the cards and slots need to know.

	boolean locked() {
		return locked;
	}

	long openedAt() {
		return openedAt;
	}

	int selectedSlot() {
		return slot;
	}

	int levelOf(Move move) {
		return shown.level(move.id());
	}

	/** The slot a move is in, or -1. */
	int slotOf(Move move) {
		return shown.slots().indexOf(move.id());
	}

	// Drawing

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		super.renderBackground(graphics, mouseX, mouseY, partialTicks);
		MoveCard card = highlighted();
		Move move = card != null ? card.move : Moves.get(shown.slots().get(slot));
		int color = move == null || card != null && !card.available ? 0x5A5A70 : move.color();
		graphics.fillGradient(0, 0, width, height, 0xB0080812, 0xD0080812);
		// Wide leaning stripes in the color of the move being looked at.
		graphics.pose().pushPose();
		SlantedButton.lean(graphics, height / 2F);
		graphics.fill(width / 5, 0, width * 3 / 5, height, ARGB32.color(26, color));
		graphics.fill(width * 3 / 5 + 8, 0, width * 3 / 5 + 20, height, ARGB32.color(34, color));
		graphics.pose().popPose();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		long now = Util.getMillis();
		scroll += (scrollTarget - scroll) * (1 - (float) Math.exp(-(now - lastFrame) / 60F));
		if (Math.abs(scrollTarget - scroll) < 0.5F) {
			scroll = scrollTarget;
		}
		lastFrame = now;
		placeCards();
		super.render(graphics, mouseX, mouseY, partialTicks);
		drawTitle(graphics, font, title);
		drawWarning(graphics);
		drawDetails(graphics);
	}

	static void drawTitle(GuiGraphics graphics, Font font, Component title) {
		graphics.pose().pushPose();
		// In front of the cards.
		graphics.pose().translate(0, 0, 20);
		SlantedButton.lean(graphics, 14);
		graphics.fill(-10, 5, Math.round(font.width(title) * 1.5F) + 22, 23, 0xE0101018);
		graphics.fill(-10, 23, Math.round(font.width(title) * 1.5F) + 22, 25, 0xFFFFE066);
		graphics.pose().translate(12, 9, 0);
		graphics.pose().scale(1.5F, 1.5F, 1);
		graphics.drawString(font, title, 0, 0, 0xFFFFFFFF);
		graphics.pose().popPose();
	}

	private void drawWarning(GuiGraphics graphics) {
		if (locked) {
			Component warning = Component.translatable("screen.wildarts.locked");
			graphics.drawString(font, warning, width - font.width(warning) - 8, 11, 0xFFFF7070);
		}
	}

	/** Whether a move makes a combo with the card the player is pointing at. */
	boolean isPartner(Move move) {
		MoveCard card = highlighted();
		return card != null && card.move != move && card.learned
			&& Combo.ALL.stream().anyMatch(combo -> combo.enabled() && combo.uses(move) && combo.uses(card.move));
	}

	/** The card the player is pointing at, or null. */
	private MoveCard highlighted() {
		return cards.stream().filter(MoveCard::isHighlighted).findFirst().orElse(null);
	}

	private void drawDetails(GuiGraphics graphics) {
		int y = height - BELOW_CARDS + 10;
		MoveCard card = highlighted();
		if (card == null) {
			String hint = Moves.all().stream().noneMatch(Move::enabled) ? "all_off" : shown.learned().isEmpty() ? "none" : "hint";
			graphics.drawCenteredString(font, Component.translatable("screen.wildarts." + hint), width / 2, y + 10, 0xFFC8C8D8);
			return;
		}
		if (!card.move.enabled()) {
			graphics.drawCenteredString(font, Component.translatable("screen.wildarts.turned_off"), width / 2, y, 0xFFFF7070);
		} else if (card.learned) {
			int level = levelOf(card.move);
			float damage = card.move.damage(level);
			Component stats = Component.translatable("screen.wildarts.stats",
				Component.translatable("move.wildarts." + card.move.id() + ".damage", Move.number(damage), Move.number(damage / 2)),
				Move.number(card.move.cooldownTicks(level) / 20F));
			graphics.drawCenteredString(font, stats, width / 2, y, 0xFF000000 | card.move.color());
		} else {
			graphics.drawCenteredString(font, card.getMessage(), width / 2, y, 0xFF9090A0);
		}
		List<FormattedCharSequence> lines = font.split(card.details(), Math.min(width - 24, 380));
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			graphics.drawCenteredString(font, lines.get(i), width / 2, y + 12 + i * 10, 0xFFFFFFFF);
		}
		if (card.learned) {
			graphics.drawCenteredString(font, nextLevel(shown, card.move), width / 2, y + 14 + Math.min(2, lines.size()) * 10, 0xFFFFE066);
		}
	}

	/** Says what the next star needs and gives. */
	static Component nextLevel(PlayerMoves moves, Move move) {
		int level = moves.level(move.id());
		if (level == 0) {
			return Component.translatable("screen.wildarts.not_learned");
		}
		if (level == Move.MAX_LEVEL) {
			return Component.translatable("screen.wildarts.mastered");
		}
		return Component.translatable("screen.wildarts.next", moves.progress(move.id()),
			ServerSettings.toLevelUp(level), move.bonus(level + 1));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

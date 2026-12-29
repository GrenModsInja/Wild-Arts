package wildarts.client;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** How much of the moves' effects to show, and whether the screen shakes. */
public class EffectsScreen extends Screen {
	private static final int BUTTON_WIDTH = 180;

	private final Screen parent;

	public EffectsScreen(Screen parent) {
		super(Component.translatable("screen.wildarts.effects"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		addRenderableWidget(new SlantedButton((width - BUTTON_WIDTH) / 2, top(), BUTTON_WIDTH, 20,
			Component.translatable("screen.wildarts.effects.amount", Component.translatable(effectsKey())), pressed -> {
				ClientSettings.setEffects(ClientSettings.effects().next());
				rebuildWidgets();
			}));
		addRenderableWidget(new SlantedButton((width - BUTTON_WIDTH) / 2, top() + 62, BUTTON_WIDTH, 20,
			Component.translatable("screen.wildarts.effects.shake",
				ClientSettings.screenShake() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF), pressed -> {
				ClientSettings.setScreenShake(!ClientSettings.screenShake());
				rebuildWidgets();
			}));
		addRenderableWidget(new SlantedButton(width / 2 - 50, height - 24, 100, 18,
			CommonComponents.GUI_BACK, pressed -> onClose()));
	}

	private static String effectsKey() {
		return "screen.wildarts.effects." + ClientSettings.effects().name().toLowerCase(Locale.ROOT);
	}

	private int top() {
		return Math.max(36, height / 2 - 62);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.fillGradient(0, 0, width, height, 0xB0080812, 0xD0080812);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		MoveScreen.drawTitle(graphics, font, title);
		describe(graphics, Component.translatable(effectsKey() + ".description"), top() + 26);
		describe(graphics, Component.translatable("screen.wildarts.effects.shake.description"), top() + 88);
		graphics.centeredText(font, Component.translatable("screen.wildarts.effects.only_you"), width / 2, top() + 120, 0xFF9090A0);
	}

	private void describe(GuiGraphicsExtractor graphics, Component text, int y) {
		for (FormattedCharSequence line : font.split(text, Math.min(width - 24, 300))) {
			graphics.centeredText(font, line, width / 2, y, 0xFFE0E0EC);
			y += 10;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

package wildarts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.joml.Matrix3x2f;

/** A button that leans to the right, like a panel in a comic. The other parts of the move menu build on it. */
class SlantedButton extends Button {
	/** How far each pixel of height leans sideways. */
	static final float SLANT = 0.14F;
	/** Milliseconds a panel takes to slide forward or back. */
	private static final float SLIDE_TIME = 120;

	/** From 0 to 1: how far the panel has moved forward. */
	protected float forward;
	private long lastFrame = Util.getMillis();

	SlantedButton(int x, int y, int width, int height, Component message, OnPress onPress) {
		super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
	}

	/** Leans everything drawn until the pose is popped. The middle of the panel stays where it is. */
	static void lean(GuiGraphicsExtractor graphics, float middleY) {
		graphics.pose().mul(new Matrix3x2f(1, 0, -SLANT, 1, SLANT * middleY, 0));
	}

	/** The mouse has to be over the leaning shape, not just its box. */
	@Override
	protected boolean areCoordinatesInRectangle(double x, double y) {
		return super.areCoordinatesInRectangle(x + SLANT * (y - (getY() + getHeight() / 2.0)), y);
	}

	/** Moves the panel forward while it should stand out, at the same speed at any frame rate. */
	protected void animate(boolean standOut) {
		long now = Util.getMillis();
		float step = (now - lastFrame) / SLIDE_TIME;
		lastFrame = now;
		forward = Math.clamp(forward + (standOut ? step : -step), 0, 1);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics) {
		animate(active && isHighlighted());
		Font font = Minecraft.getInstance().font;
		graphics.pose().pushMatrix();
		lean(graphics, getY() + getHeight() / 2F);
		graphics.fill(getX(), getY(), getRight(), getBottom(), ARGB.srgbLerp(forward, 0xD0181824, 0xF0F4F4FF));
		graphics.outline(getX(), getY(), getWidth(), getHeight(), active ? 0xFFB8B8D0 : 0xFF50505C);
		graphics.pose().popMatrix();
		int color = !active ? 0xFF70707C : forward > 0.5F ? 0xFF181824 : 0xFFFFFFFF;
		graphics.text(font, getMessage().getVisualOrderText(), getX() + (getWidth() - font.width(getMessage())) / 2,
			getY() + (getHeight() - 8) / 2, color, forward <= 0.5F);
	}
}

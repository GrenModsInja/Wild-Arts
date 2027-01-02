package wildarts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.Util;
import org.joml.Matrix4f;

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
	static void lean(GuiGraphics graphics, float middleY) {
		graphics.pose().mulPose(new Matrix4f().m10(-SLANT).m30(SLANT * middleY));
	}

	/** The mouse has to be over the leaning shape, not just its box. */
	protected boolean contains(double x, double y) {
		double straight = x + SLANT * (y - (getY() + getHeight() / 2.0));
		return straight >= getX() && straight < getRight() && y >= getY() && y < getBottom();
	}

	@Override
	protected boolean clicked(double x, double y) {
		return isMouseOver(x, y);
	}

	@Override
	public boolean isMouseOver(double x, double y) {
		return active && visible && contains(x, y);
	}

	/** Under the mouse, or picked with the keyboard. A button that was clicked doesn't keep standing out. */
	boolean isHighlighted() {
		return Minecraft.getInstance().getLastInputType().isKeyboard() ? isFocused() : isHovered();
	}

	/** Moves the panel forward while it should stand out, at the same speed at any frame rate. */
	protected void animate(boolean standOut) {
		long now = Util.getMillis();
		float step = (now - lastFrame) / SLIDE_TIME;
		lastFrame = now;
		forward = Math.clamp(forward + (standOut ? step : -step), 0, 1);
	}

	@Override
	protected final void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
		// Minecraft only checked the box.
		isHovered = contains(mouseX, mouseY);
		draw(graphics);
	}

	protected void draw(GuiGraphics graphics) {
		animate(active && isHighlighted());
		Font font = Minecraft.getInstance().font;
		graphics.pose().pushPose();
		lean(graphics, getY() + getHeight() / 2F);
		graphics.fill(getX(), getY(), getRight(), getBottom(), ARGB32.lerp(forward, 0xD0181824, 0xF0F4F4FF));
		graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), active ? 0xFFB8B8D0 : 0xFF50505C);
		graphics.pose().popPose();
		int color = !active ? 0xFF70707C : forward > 0.5F ? 0xFF181824 : 0xFFFFFFFF;
		graphics.drawString(font, getMessage().getVisualOrderText(), getX() + (getWidth() - font.width(getMessage())) / 2,
			getY() + (getHeight() - 8) / 2, color, forward <= 0.5F);
	}
}

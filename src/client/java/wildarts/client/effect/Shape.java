package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

/** Something drawn in the world for a short time. */
abstract class Shape {
	/** Everything is drawn relative to this point, so it stays exact far from the middle of the world. */
	protected final Vec3 origin;
	private final int life;
	protected int age;

	protected Shape(Vec3 origin, int life) {
		this.origin = origin;
		this.life = life;
	}

	/** Returns whether it is over. */
	boolean tick() {
		return ++age >= life;
	}

	/** From 0 when it starts to 1 when it is over. */
	protected float progress(float partialTicks) {
		return Math.min(1, (age + partialTicks) / life);
	}

	/** From 0 right in front of the camera to 1 a few blocks away, so nothing covers the player's view. */
	protected static float clearView(Vec3 at) {
		double distance = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(at);
		return (float) Math.clamp((distance - 1.5) / 2.5, 0, 1);
	}

	abstract void draw(PoseStack pose, SubmitNodeCollector collector, float partialTicks);

	/** One flat piece. The first two corners get one color, and the last two another, so it can fade across. */
	protected static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int from, int to) {
		corner(pose, buffer, a, from);
		corner(pose, buffer, b, from);
		corner(pose, buffer, c, to);
		corner(pose, buffer, d, to);
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int color) {
		buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color);
	}
}

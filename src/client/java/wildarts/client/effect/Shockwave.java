package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A ring that spreads over the ground and stops exactly where the move stops reaching. */
final class Shockwave extends Shape {
	private static final int SIDES = 48;
	private static final int STEPS = 10;
	private static final double BAND = 0.9;
	private static final double WALL = 0.45;

	private final double radius;
	private final int color;
	/** How high the ground is at each angle and distance, compared to the middle. NaN where there is none. */
	private final double[][] heights = new double[SIDES][STEPS + 1];

	Shockwave(Level level, Vec3 center, double radius, int color, int life) {
		super(center, life);
		this.radius = radius;
		this.color = color;
		for (int side = 0; side < SIDES; side++) {
			for (int step = 0; step <= STEPS; step++) {
				Vec3 at = center.add(around(side + 0.5, radius * step / STEPS));
				BlockPos ground = Ground.block(level, at.x, at.y, at.z);
				heights[side][step] = ground == null ? Double.NaN : Ground.top(level, ground) - center.y + 0.04;
			}
		}
	}

	private static Vec3 around(double side, double distance) {
		double angle = side * Math.PI * 2 / SIDES;
		return new Vec3(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
	}

	/** Fast at first, then slower. */
	static double reach(double radius, float progress) {
		return radius * (1 - (1 - progress) * (1 - progress));
	}

	@Override
	void draw(PoseStack pose, SubmitNodeCollector collector, float partialTicks) {
		float progress = progress(partialTicks);
		double outer = reach(radius, progress);
		double inner = Math.max(0, outer - BAND);
		int step = (int) Math.round(outer / radius * STEPS);
		int strong = ARGB.color((int) (230 * (1 - progress * progress)), color);
		int clear = ARGB.color(0, color);
		collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (last, buffer) -> {
			for (int side = 0; side < SIDES; side++) {
				double y = heights[side][step];
				if (Double.isNaN(y)) {
					continue;
				}
				Vec3 up = new Vec3(0, y, 0);
				Vec3 left = around(side, outer).add(up);
				Vec3 right = around(side + 1, outer).add(up);
				quad(last, buffer, left, right, around(side + 1, inner).add(up), around(side, inner).add(up), strong, clear);
				quad(last, buffer, left, right, right.add(0, WALL, 0), left.add(0, WALL, 0), strong, clear);
			}
		});
	}
}

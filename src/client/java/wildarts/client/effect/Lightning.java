package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** A jagged bolt with branches. It jumps to a new path every other tick, so it flickers. */
final class Lightning extends Shape {
	private static final int LIFE = 8;
	private static final double BEND_EVERY = 0.9;

	private final Vec3 end;
	private final int color;
	private final int branches;
	private final RandomSource random = RandomSource.create();
	private List<List<Vec3>> paths;

	Lightning(Vec3 from, Vec3 to, int color, int branches) {
		super(from, LIFE);
		end = to.subtract(from);
		this.color = color;
		this.branches = branches;
		findPaths();
	}

	@Override
	boolean tick() {
		if (age % 2 == 1) {
			findPaths();
		}
		return super.tick();
	}

	private void findPaths() {
		List<List<Vec3>> found = new ArrayList<>();
		List<Vec3> main = jagged(Vec3.ZERO, end);
		found.add(main);
		for (int i = 0; i < branches && main.size() > 2; i++) {
			Vec3 start = main.get(1 + random.nextInt(main.size() - 2));
			Vec3 way = end.normalize().add(wobble(1.8)).normalize().scale(0.8 + random.nextDouble() * 1.4);
			found.add(jagged(start, start.add(way)));
		}
		paths = found;
	}

	private List<Vec3> jagged(Vec3 from, Vec3 to) {
		int bends = Math.max(2, (int) (from.distanceTo(to) / BEND_EVERY));
		List<Vec3> path = new ArrayList<>();
		for (int bend = 0; bend <= bends; bend++) {
			Vec3 at = from.lerp(to, bend / (double) bends);
			path.add(bend == 0 || bend == bends ? at : at.add(wobble(0.55)));
		}
		return path;
	}

	private Vec3 wobble(double size) {
		return new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).scale(size);
	}

	@Override
	void draw(PoseStack pose, SubmitNodeCollector collector, float partialTicks) {
		float fade = 1 - progress(partialTicks);
		List<List<Vec3>> now = paths;
		collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (last, buffer) -> {
			for (int i = 0; i < now.size(); i++) {
				line(last, buffer, now.get(i), i == 0 ? 0.045 : 0.025, ARGB.color((int) (170 * fade), color));
				line(last, buffer, now.get(i), i == 0 ? 0.022 : 0.012, ARGB.color((int) (255 * fade), 0xFFFFF0));
			}
		});
		collector.submitCustomGeometry(pose, RenderTypes.lightning(), (last, buffer) -> {
			for (int i = 0; i < now.size(); i++) {
				line(last, buffer, now.get(i), i == 0 ? 0.12 : 0.06, ARGB.color((int) (90 * fade), color));
			}
		});
	}

	/** Thin at the player's hand, so it does not cover their view, and full size two blocks away. */
	private static double thickness(Vec3 at) {
		return Math.min(1, 0.2 + at.length() * 0.4);
	}

	/** Two crossed strips for each piece, so it looks solid from every side. */
	private static void line(PoseStack.Pose pose, VertexConsumer buffer, List<Vec3> path, double width, int color) {
		for (int i = 1; i < path.size(); i++) {
			Vec3 a = path.get(i - 1);
			Vec3 b = path.get(i);
			Vec3 way = b.subtract(a).normalize();
			Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
			Vec3 up = way.cross(side);
			strip(pose, buffer, a, b, side, width, color);
			strip(pose, buffer, a, b, up, width, color);
		}
	}

	private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 side, double width, int color) {
		Vec3 start = side.scale(width * thickness(a));
		Vec3 end = side.scale(width * thickness(b));
		quad(pose, buffer, a.subtract(start), a.add(start), b.add(end), b.subtract(end), color, color);
	}
}

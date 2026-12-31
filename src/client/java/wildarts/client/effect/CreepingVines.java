package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Thorny vines that race along the ground to the target, then fade. */
final class CreepingVines extends Shape {
	private static final int LIFE = 18;
	private static final float GROW_TICKS = 3;
	private static final int FADE_FROM = 11;
	private static final double STEP = 0.35;
	private static final int DARK = 0x3C7A24;
	private static final int LIGHT = 0x7CC24A;

	private final List<List<Vec3>> strands = new ArrayList<>();
	/** Vines don't glow, so they are darker at night and in caves. */
	private final float light;

	CreepingVines(Level level, Vec3 from, Vec3 to, int count) {
		super(from, LIFE);
		light = 0.3F + 0.7F * level.getMaxLocalRawBrightness(BlockPos.containing(from).above()) / 15F;
		Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
		int steps = Math.max(2, (int) (flat.length() / STEP));
		Vec3 side = flat.normalize().yRot((float) Math.PI / 2);
		for (int strand = 0; strand < count; strand++) {
			List<Vec3> path = new ArrayList<>();
			for (int i = 0; i <= steps; i++) {
				double along = i / (double) steps;
				// They weave around each other, and meet at both ends.
				double sway = Math.sin(i * 0.55 + strand * Math.PI * 2 / count) * 0.38 * Math.min(1, Math.min(i, steps - i) / 3.0);
				Vec3 at = from.lerp(to, along).add(side.scale(sway));
				BlockPos ground = Ground.block(level, at.x, at.y, at.z);
				double y = ground == null ? at.y : Ground.top(level, ground);
				double arch = 0.1 + 0.08 * Math.cos(i * 0.9 + strand * 2);
				path.add(new Vec3(at.x, y + arch, at.z).subtract(from));
			}
			strands.add(path);
		}
	}

	@Override
	void draw(PoseStack pose, SubmitNodeCollector collector, float partialTicks) {
		float time = age + partialTicks;
		float grown = Math.min(1, time / GROW_TICKS);
		float fade = Math.clamp(1 - (time - FADE_FROM) / (LIFE - FADE_FROM), 0, 1);
		collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (last, buffer) -> {
			for (int strand = 0; strand < strands.size(); strand++) {
				vine(last, buffer, strands.get(strand), grown, fade, strand % 2 == 0 ? DARK : LIGHT);
			}
		});
	}

	private void vine(PoseStack.Pose pose, VertexConsumer buffer, List<Vec3> path, float grown, float fade, int color) {
		int end = (int) ((path.size() - 1) * grown);
		for (int i = 1; i <= end; i++) {
			Vec3 a = path.get(i - 1);
			Vec3 b = path.get(i);
			Vec3 side = b.subtract(a).cross(new Vec3(0, 1, 0)).normalize().scale(0.05);
			Vec3 up = new Vec3(0, 0.05, 0);
			int from = color(color, a, fade);
			int to = color(color, b, fade);
			quad(pose, buffer, a.subtract(side), a.add(side), b.add(side), b.subtract(side), from, to);
			quad(pose, buffer, a.subtract(up), a.add(up), b.add(up), b.subtract(up), from, to);
			if (i % 3 == 0) {
				// A thorn, on one side and then the other.
				Vec3 out = side.scale(i % 2 == 0 ? 3.5 : -3.5).add(0, 0.12, 0);
				Vec3 base = b.subtract(a).scale(0.25);
				quad(pose, buffer, a.subtract(base), a.add(base), a.add(out), a.add(out), from, color(LIGHT, a, fade));
			}
		}
	}

	private int color(int color, Vec3 at, float fade) {
		return ARGB.color((int) (255 * fade * clearView(origin.add(at))), ARGB.scaleRGB(color, light));
	}
}

package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Dark streaks that rush from where a player vanished to where they come out. */
final class ShadowStreak extends Shape {
	private static final int LIFE = 10;
	/** When the front arrives. The back sets off at the same time, and arrives at the end. */
	private static final float RUSH_TICKS = 3;
	private static final int PIECES = 10;
	private static final double TALL = 1.7;
	private static final int DARK = 0x1E0B3D;
	private static final int LIGHT = 0x9A4DF0;

	private final Vec3 way;
	private final Vec3 side;
	private final double[] heights;
	private final double[] bends;

	ShadowStreak(Vec3 from, Vec3 to, int count, RandomSource random) {
		super(from, LIFE);
		way = to.subtract(from);
		side = new Vec3(-way.z, 0, way.x).normalize();
		heights = new double[count];
		bends = new double[count];
		for (int i = 0; i < count; i++) {
			heights[i] = TALL * (i + 0.5) / count;
			bends[i] = (random.nextDouble() - 0.5) * 1.6;
		}
	}

	@Override
	void draw(PoseStack pose, SubmitNodeCollector collector, float partialTicks) {
		float time = age + partialTicks;
		double front = Math.min(1, time / RUSH_TICKS);
		double back = Math.clamp((time - RUSH_TICKS) / (LIFE - RUSH_TICKS), 0, 1);
		collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (last, buffer) -> {
			for (int streak = 0; streak < heights.length; streak++) {
				for (int i = 0; i < PIECES; i++) {
					double start = back + (front - back) * i / PIECES;
					double end = back + (front - back) * (i + 1) / PIECES;
					int color = streak % 2 == 0 ? DARK : LIGHT;
					double wide = streak % 2 == 0 ? 0.16 : 0.05;
					Vec3 a = on(start, streak);
					Vec3 b = on(end, streak);
					// Thin at both ends.
					Vec3 aTall = new Vec3(0, wide * Math.sin(Math.PI * i / PIECES), 0);
					Vec3 bTall = new Vec3(0, wide * Math.sin(Math.PI * (i + 1) / PIECES), 0);
					quad(last, buffer, a.subtract(aTall), a.add(aTall), b.add(bTall), b.subtract(bTall), color(color, a), color(color, b));
				}
			}
		});
	}

	/** They bow apart in the middle, and meet at both ends. */
	private Vec3 on(double along, int streak) {
		return way.scale(along).add(side.scale(bends[streak] * Math.sin(Math.PI * along))).add(0, heights[streak], 0);
	}

	private int color(int color, Vec3 at) {
		return ARGB.color((int) (220 * clearView(origin.add(at))), color);
	}
}

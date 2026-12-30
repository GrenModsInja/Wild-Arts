package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.Vec3;
import wildarts.move.RimeShard;

/** A pointed ice crystal that flies tip first, with two smaller ones growing out of it. */
public class RimeShardRenderer extends ModelRenderer<RimeShard> {
	private static final float DEGREES_PER_TICK = 14;
	private static final int[] COLORS = {0xFFF9FFFF, 0xFF85EAFF, 0xFFAE96FF, 0xFF7264E1, 0xFF35C5F8, 0xFFC9F4FF};

	public RimeShardRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(FlyingState state, PoseStack pose, SubmitNodeCollector collector) {
		int light = state.lightCoords;
		pose.rotateDegrees(Axis.ZP, state.turned(DEGREES_PER_TICK));
		crystal(pose, collector, 1, light);
		for (int angle : new int[] {20, 200}) {
			pose.pushPose();
			pose.rotateDegrees(Axis.ZP, angle);
			pose.translate(0, 0.14, -0.2);
			pose.rotateDegrees(Axis.XP, -20);
			crystal(pose, collector, 0.4, light);
			pose.popPose();
		}
	}

	private static void crystal(PoseStack pose, SubmitNodeCollector collector, double size, int light) {
		solid(pose, collector, (last, buffer) -> {
			for (int i = 0; i < COLORS.length; i++) {
				int next = (i + 1) % COLORS.length;
				// The end, the widest part, and the long point.
				strip(last, buffer, i, 0.05 * size, -0.5 * size, 0.17 * size, -0.15 * size, COLORS[next], light);
				strip(last, buffer, i, 0.17 * size, -0.15 * size, 0.14 * size, 0.25 * size, COLORS[i], light);
				strip(last, buffer, i, 0.14 * size, 0.25 * size, 0, 0.7 * size, COLORS[next], light);
				strip(last, buffer, i, 0, -0.5 * size, 0.05 * size, -0.5 * size, COLORS[i], light);
			}
		});
	}

	/** One of the six long sides, from one distance along the crystal to another. */
	private static void strip(PoseStack.Pose pose, VertexConsumer buffer, int i, double wide1, double z1, double wide2, double z2, int color, int light) {
		Vec3 a = around(i, wide1, z1);
		Vec3 b = around(i + 1, wide1, z1);
		Vec3 c = around(i + 1, wide2, z2);
		Vec3 d = around(i, wide2, z2);
		side(pose, buffer, a, b, c, d, color, light);
	}

	private static Vec3 around(double corner, double wide, double z) {
		double angle = corner * Math.TAU / COLORS.length;
		return new Vec3(Math.cos(angle) * wide, Math.sin(angle) * wide, z);
	}
}

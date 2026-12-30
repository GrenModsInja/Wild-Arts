package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.Vec3;
import wildarts.move.Cinder;

/** A tumbling ember: a bright cube with a darker one stuck through it. */
public class CinderRenderer extends ModelRenderer<Cinder> {
	private static final float DEGREES_PER_TICK = 23;
	private static final int YELLOW = 0xFFFFFDA1;
	private static final int GOLD = 0xFFFFE336;
	private static final int AMBER = 0xFFFF9F12;
	private static final int ORANGE = 0xFFFF600A;
	private static final int RED = 0xFFE31C15;
	private static final int DARK_RED = 0xFF860E2A;
	/** The colors of one side, in four rows of four. */
	private static final int[] BRIGHT = {
		ORANGE, AMBER, GOLD, ORANGE,
		AMBER, YELLOW, YELLOW, GOLD,
		GOLD, YELLOW, GOLD, AMBER,
		RED, GOLD, AMBER, ORANGE,
	};
	private static final int[] DARK = {
		DARK_RED, RED, ORANGE, RED,
		RED, ORANGE, AMBER, RED,
		ORANGE, AMBER, ORANGE, RED,
		DARK_RED, RED, RED, DARK_RED,
	};

	public CinderRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(FlyingState state, PoseStack pose, SubmitNodeCollector collector) {
		int light = state.lightCoords;
		pose.rotateDegrees(Axis.XP, state.turned(DEGREES_PER_TICK));
		pose.rotateDegrees(Axis.ZP, state.turned(DEGREES_PER_TICK * 0.6F));
		solid(pose, collector, (last, buffer) -> cube(last, buffer, 0.36, BRIGHT, light));
		pose.rotateDegrees(Axis.XP, 45);
		pose.rotateDegrees(Axis.YP, 45);
		solid(pose, collector, (last, buffer) -> cube(last, buffer, 0.34, DARK, light));
	}

	private static void cube(PoseStack.Pose pose, VertexConsumer buffer, double size, int[] colors, int light) {
		Vec3 x = new Vec3(size, 0, 0);
		Vec3 y = new Vec3(0, size, 0);
		Vec3 z = new Vec3(0, 0, size);
		face(pose, buffer, x, y, z, colors, light);
		face(pose, buffer, y, x, z.reverse(), colors, light);
		face(pose, buffer, y, z, x, colors, light);
		face(pose, buffer, z, y, x.reverse(), colors, light);
		face(pose, buffer, z, x, y, colors, light);
		face(pose, buffer, x, z, y.reverse(), colors, light);
	}

	/** One face of a cube, split into as many squares as there are colors. */
	private static void face(PoseStack.Pose pose, VertexConsumer buffer, Vec3 across, Vec3 along, Vec3 out, int[] colors, int light) {
		int cells = (int) Math.sqrt(colors.length);
		Vec3 corner = out.subtract(across).subtract(along).scale(0.5);
		Vec3 right = across.scale(1.0 / cells);
		Vec3 up = along.scale(1.0 / cells);
		for (int i = 0; i < colors.length; i++) {
			Vec3 a = corner.add(right.scale(i % cells)).add(up.scale(i / cells));
			side(pose, buffer, a, a.add(right), a.add(right).add(up), a.add(up), colors[i], light);
		}
	}
}

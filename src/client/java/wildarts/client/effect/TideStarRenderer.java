package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import wildarts.move.TideStar;

/** The item from Tide Shuriken, spinning flat like a real thrown star. */
public class TideStarRenderer extends ThrownItemRenderer<TideStar> {
	private static final float SIZE = 1.4F;
	private static final float THICKNESS = 1.4F;
	private static final float DEGREES_PER_TICK = 47;
	/** Not completely flat, or the player who threw it would only see a thin line. */
	private static final float TILT = -125;
	/** Items on the ground are drawn this much too high, and it should spin around its middle. */
	private static final float MIDDLE = 0.125F;

	public TideStarRenderer(EntityRendererProvider.Context context) {
		super(context, SIZE, true);
	}

	@Override
	public ThrownItemRenderState createRenderState() {
		return new FlyingState();
	}

	@Override
	public void extractRenderState(TideStar star, ThrownItemRenderState state, float partialTicks) {
		super.extractRenderState(star, state, partialTicks);
		((FlyingState) state).read(star, partialTicks);
	}

	@Override
	public void submit(ThrownItemRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		FlyingState flying = (FlyingState) state;
		pose.pushPose();
		flying.aim(pose);
		pose.rotateDegrees(Axis.XP, TILT);
		pose.rotateDegrees(Axis.ZP, flying.turned(DEGREES_PER_TICK));
		pose.scale(SIZE, SIZE, SIZE * THICKNESS);
		pose.translate(0, -MIDDLE, 0);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}
}

package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ItemSupplier;

/** A thrown item that spins as it flies. */
public class SpinningItemRenderer<T extends Entity & ItemSupplier> extends ThrownItemRenderer<T> {
	private static final float DEGREES_PER_TICK = 47;
	/** Items on the ground are drawn this much too high, and it should spin around its middle. */
	private static final float MIDDLE = 0.125F;

	private static final class SpinState extends ThrownItemRenderState {
		private float degrees;
	}

	private final float size;

	public SpinningItemRenderer(EntityRendererProvider.Context context, float size) {
		super(context, size, true);
		this.size = size;
	}

	@Override
	public ThrownItemRenderState createRenderState() {
		return new SpinState();
	}

	@Override
	public void extractRenderState(T entity, ThrownItemRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		((SpinState) state).degrees = (entity.tickCount + partialTicks) * DEGREES_PER_TICK;
	}

	@Override
	public void submit(ThrownItemRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.scale(size, size, size);
		pose.rotate(camera.orientation);
		pose.translate(0, MIDDLE, 0);
		pose.rotateDegrees(Axis.ZP, ((SpinState) state).degrees);
		pose.translate(0, -MIDDLE, 0);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}
}

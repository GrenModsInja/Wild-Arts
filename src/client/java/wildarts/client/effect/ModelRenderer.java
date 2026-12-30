package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Draws a flying shot as a small glowing 3D model made of plain colored sides. */
abstract class ModelRenderer<T extends Entity> extends EntityRenderer<T, FlyingState> {
	/** All white, so that each side can have its own color. */
	private static final RenderType PLAIN =
		RenderTypes.entityCutout(Identifier.fromNamespaceAndPath("wildarts", "textures/entity/plain.png"));

	protected ModelRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	/** Draws the model around the middle of the shot, with Z pointing forward. */
	protected abstract void draw(FlyingState state, PoseStack pose, SubmitNodeCollector collector);

	@Override
	public FlyingState createRenderState() {
		return new FlyingState();
	}

	@Override
	public void extractRenderState(T shot, FlyingState state, float partialTicks) {
		super.extractRenderState(shot, state, partialTicks);
		state.read(shot, partialTicks);
	}

	@Override
	protected int getBlockLightLevel(T shot, BlockPos pos) {
		return 15;
	}

	@Override
	public void submit(FlyingState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		state.aim(pose);
		draw(state, pose, collector);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}

	protected static void solid(PoseStack pose, SubmitNodeCollector collector, SubmitNodeCollector.CustomGeometryRenderer sides) {
		collector.submitCustomGeometry(pose, PLAIN, sides);
	}

	/** One side of the model, always lit from above, because these make their own light. */
	protected static void side(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, int light) {
		for (Vec3 at : new Vec3[] {a, b, c, d}) {
			buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(0.5F, 0.5F)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(0, 1, 0);
		}
	}
}

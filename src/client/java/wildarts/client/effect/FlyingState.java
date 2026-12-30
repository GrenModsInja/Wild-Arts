package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** What is needed to draw a flying shot: where it is going and how far it has turned. */
final class FlyingState extends ThrownItemRenderState {
	private float yaw;
	private float pitch;
	private float age;

	void read(Entity shot, float partialTicks) {
		Vec3 going = shot.getDeltaMovement();
		yaw = (float) Math.toDegrees(Math.atan2(going.x, going.z));
		pitch = (float) -Math.toDegrees(Math.asin(going.normalize().y));
		// Shots thrown together should not turn in step.
		age = shot.tickCount + partialTicks + shot.getId() % 7;
	}

	/** Moves to the middle of the shot and turns so that forward (Z) is where it is going. */
	void aim(PoseStack pose) {
		pose.translate(0, boundingBoxHeight / 2, 0);
		pose.rotateDegrees(Axis.YP, yaw);
		pose.rotateDegrees(Axis.XP, pitch);
	}

	float turned(float degreesPerTick) {
		return age * degreesPerTick % 360;
	}
}

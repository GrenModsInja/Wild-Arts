package wildarts.client.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wildarts.client.effect.ScreenShake;

/** Turns the camera a little while the screen shakes. The player's own aim stays the same. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	private float xRot;
	@Shadow
	private float yRot;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void wildarts$shake(float partialTicks, CallbackInfo callback) {
		if (ScreenShake.isShaking()) {
			setRotation(yRot + ScreenShake.turn(partialTicks), xRot + ScreenShake.tilt(partialTicks));
		}
	}
}

package wildarts.client.effect;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import wildarts.client.ClientSettings;

/** A short shake that fades out. Also follows Minecraft's own Distortion Effects slider. */
public final class ScreenShake {
	private static final int TICKS = 10;
	private static final double FELT_FROM = 14;
	private static final float DEGREES = 1.6F;

	private static int ticksLeft;
	private static float strength;

	private ScreenShake() {
	}

	/** Weaker the farther away it is. */
	static void start(Vec3 at) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!ClientSettings.screenShake() || minecraft.player == null) {
			return;
		}
		double near = 1 - minecraft.player.position().distanceTo(at) / FELT_FROM;
		if (near > 0) {
			strength = (float) near * DEGREES * minecraft.options.screenEffectScale().get().floatValue();
			ticksLeft = TICKS;
		}
	}

	static void tick() {
		ticksLeft = Math.max(0, ticksLeft - 1);
	}

	static void stop() {
		ticksLeft = 0;
	}

	public static boolean isShaking() {
		return ticksLeft > 0;
	}

	public static float turn(float partialTicks) {
		return wave(partialTicks, 2.1F) * 0.7F;
	}

	public static float tilt(float partialTicks) {
		return wave(partialTicks, 2.9F);
	}

	private static float wave(float partialTicks, float speed) {
		float left = Math.max(0, ticksLeft - partialTicks) / TICKS;
		return (float) Math.sin((1 - left) * TICKS * speed) * left * left * strength;
	}
}

package wildarts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import wildarts.move.Combo;
import wildarts.move.Marks;
import wildarts.move.Matchup;
import wildarts.move.Move;

/** Works out what the player is aiming at, and shows which targets are soaked or frosted. */
final class AimHints {
	private static final double RANGE = 20;

	private static LivingEntity target;

	private AimHints() {
	}

	/** Once per tick. */
	static void update(Minecraft minecraft) {
		target = null;
		if (minecraft.player == null || minecraft.level == null || minecraft.isPaused()) {
			return;
		}
		if (ProjectileUtil.getHitResultOnViewVector(minecraft.player, AimHints::canAimAt, RANGE) instanceof EntityHitResult hit) {
			target = (LivingEntity) hit.getEntity();
		}
		for (Entity entity : minecraft.level.entitiesForRendering()) {
			if (entity instanceof LivingEntity living) {
				if (Marks.isSoaked(living)) {
					sprinkle(living, ParticleTypes.FALLING_WATER);
				}
				if (Marks.isFrosted(living)) {
					sprinkle(living, ParticleTypes.SNOWFLAKE);
				}
			}
		}
	}

	private static boolean canAimAt(Entity entity) {
		Minecraft minecraft = Minecraft.getInstance();
		return entity instanceof LivingEntity living && living.isAlive() && living != minecraft.player
			&& !living.isSpectator() && !living.isInvisibleTo(minecraft.player);
	}

	private static void sprinkle(LivingEntity target, ParticleOptions particle) {
		target.level().addParticle(particle, target.getRandomX(0.6), target.getRandomY(), target.getRandomZ(0.6), 0, 0, 0);
	}

	/** The combo this move would finish on the target the player is aiming at, or null. */
	static Combo combo(Move move) {
		if (target == null) {
			return null;
		}
		Combo combo = Combo.ready(move, target);
		return combo != null && target.distanceTo(Minecraft.getInstance().player) <= combo.reach() ? combo : null;
	}

	static Matchup matchup(Move move) {
		return target == null ? Matchup.NORMAL : Matchup.of(move, target);
	}
}

package wildarts.move;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Instantly zaps the target the player looks at, then jumps to two more nearby, or four at level 5. */
public class ArcBoltMove extends Move {
	private static final double RANGE = 16;
	private static final double JUMP_RADIUS = 5;
	private static final int JUMPS = 2;
	private static final int JUMPS_MAX = 4;

	public ArcBoltMove() {
		super("arc_bolt", 120, 0xFFE34D);
	}

	@Override
	public float damage(int moveLevel) {
		return moveLevel >= 3 ? 7 : 6;
	}

	@Override
	public int chance() {
		return 20;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		HitResult hit = ProjectileUtil.getHitResultOnViewVector(player,
			entity -> entity instanceof LivingEntity target && Targets.canHit(player, target), RANGE);
		// Start a little low and to the side, so the bolt does not cover the player's view.
		Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.6))
			.add(new Vec3(-0.35, -0.3, 0).yRot((float) Math.toRadians(-player.getYRot())));

		if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity first) {
			List<LivingEntity> others = Targets.near(level, player, first.getBoundingBox().getCenter(), JUMP_RADIUS).stream()
				.filter(target -> target != first && first.hasLineOfSight(target))
				.sorted(Comparator.comparingDouble(first::distanceToSqr)).limit(moveLevel >= MAX_LEVEL ? JUMPS_MAX : JUMPS).toList();
			zap(level, player, hand, first, damage(moveLevel));
			for (LivingEntity target : others) {
				zap(level, player, first.getBoundingBox().getCenter(), target, damage(moveLevel) / 2);
			}
		} else {
			drawBolt(level, hand, hit.getLocation());
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5F, 1.7F);
		return true;
	}

	private static void zap(ServerLevel level, ServerPlayer player, Vec3 from, LivingEntity target, float damage) {
		drawBolt(level, from, target.getBoundingBox().getCenter());
		if (Hits.hurt(level, player, target, Moves.ARC_BOLT, damage, level.damageSources().playerAttack(player))) {
			Bonus.PARALYZED.tryOn(level, player, target);
		}
	}

	/** Draws a jagged line of sparks. */
	private static void drawBolt(ServerLevel level, Vec3 from, Vec3 to) {
		int bends = Math.max(1, (int) (from.distanceTo(to) / 1.2));
		Vec3 start = from;
		for (int bend = 1; bend <= bends; bend++) {
			Vec3 end = from.lerp(to, bend / (double) bends);
			if (bend < bends) {
				end = end.add(jitter(level), jitter(level), jitter(level));
			}
			int sparks = Math.max(1, (int) (start.distanceTo(end) / 0.12));
			for (int i = 0; i < sparks; i++) {
				Vec3 spark = start.lerp(end, i / (double) sparks);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y, spark.z, 1, 0, 0, 0, 0);
			}
			start = end;
		}
	}

	private static double jitter(ServerLevel level) {
		return (level.getRandom().nextDouble() - 0.5) * 0.5;
	}
}

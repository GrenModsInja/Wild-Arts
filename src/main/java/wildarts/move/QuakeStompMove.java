package wildarts.move;

import wildarts.MoveEffect;
import wildarts.MoveSound;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Hurts and pushes back everything standing near the player. Level 5 reaches farther. */
public class QuakeStompMove extends Move {
	private static final double RADIUS = 4.5;
	private static final double RADIUS_MAX = 6.5;

	public QuakeStompMove() {
		super("quake_stomp", 160, 0xC98B4B);
	}

	@Override
	protected float normalDamage(int moveLevel) {
		return moveLevel >= 3 ? 7 : 6;
	}

	@Override
	public int chance() {
		return 20;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		if (!player.onGround()) {
			return false;
		}
		double radius = moveLevel >= MAX_LEVEL ? RADIUS_MAX : RADIUS;
		float damage = damage(moveLevel);
		DamageSource source = level.damageSources().playerAttack(player);
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
			player.getBoundingBox().inflate(radius, 1, radius), target -> canHit(player, target, radius))) {
			if (Hits.hurt(level, player, target, this, damage, source)) {
				target.knockback(0.9, player.getX() - target.getX(), player.getZ() - target.getZ(), source, damage);
				Bonus.DAZED.tryOn(level, player, target);
			}
		}

		MoveEffect.show(level, MoveEffect.Kind.QUAKE, player.position(), radius);
		MoveSound.QUAKE_STOMP.play(level, player.position());
		return true;
	}

	private static boolean canHit(ServerPlayer player, LivingEntity target, double radius) {
		return Targets.canHit(player, target) && target.onGround() && target.distanceTo(player) <= radius;
	}
}

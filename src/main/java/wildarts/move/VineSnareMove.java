package wildarts.move;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import wildarts.MoveEffect;
import wildarts.MoveSound;

/** Sends vines along the ground that hold the target the player looks at. Level 5 also holds two more nearby. */
public class VineSnareMove extends Move {
	static final double RANGE = 14;
	private static final double SPREAD_RADIUS = 4;
	private static final int SPREAD = 2;
	private static final int HOLD_TICKS = 60;
	/** On mobs that were wet. */
	private static final int OVERGROWTH_TICKS = 100;
	/** Long enough for every shot of a level 5 Cinder Burst to land. */
	private static final int BURN_TICKS = 30;
	private static final int HOLD_PLAYER_TICKS = 20;
	/** Enough Slowness to stop walking completely. */
	private static final int HOLD_LEVEL = 9;
	/** A little higher than a jump. */
	private static final double REACH_UP = 1.5;

	public VineSnareMove() {
		super("vine_snare", 160, 0x6DBB3C);
	}

	@Override
	protected float normalDamage(int moveLevel) {
		return moveLevel >= 3 ? 4 : 3;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		HitResult hit = ProjectileUtil.getHitResultOnViewVector(player,
			entity -> entity instanceof LivingEntity target && Targets.canHit(player, target), RANGE);
		if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity first) {
			List<LivingEntity> others = moveLevel < MAX_LEVEL ? List.of()
				: Targets.near(level, player, first.getBoundingBox().getCenter(), SPREAD_RADIUS).stream()
					.filter(target -> target != first && first.hasLineOfSight(target))
					.sorted(Comparator.comparingDouble(first::distanceToSqr)).limit(SPREAD).toList();
			snare(level, player, player.position(), first, damage(moveLevel));
			for (LivingEntity target : others) {
				snare(level, player, first.position(), target, damage(moveLevel));
			}
		} else {
			MoveEffect.line(level, MoveEffect.Kind.VINES, player.position(), hit.getLocation());
		}
		MoveSound.VINE_SNARE.play(level, player.position());
		return true;
	}

	private static void snare(ServerLevel level, ServerPlayer player, Vec3 from, LivingEntity target, float damage) {
		MoveEffect.line(level, MoveEffect.Kind.VINES, from, target.position());
		boolean overgrowth = Combo.ready(Moves.VINE_SNARE, target) == Combo.OVERGROWTH;
		Hits.hurt(level, player, target, Moves.VINE_SNARE, damage, level.damageSources().playerAttack(player));
		if (target.isAlive() && canReach(target)) {
			hold(player, target, overgrowth ? OVERGROWTH_TICKS : HOLD_TICKS);
		}
	}

	/** Vines grow from the ground or through water, so they can't hold something flying above them. */
	static boolean canReach(LivingEntity target) {
		return target.isInWater() || !target.level().noCollision(target, target.getBoundingBox().expandTowards(0, -REACH_UP, 0));
	}

	/** Players get out sooner, and can't be held if a move just held them. */
	private static void hold(ServerPlayer player, LivingEntity target, int mobTicks) {
		boolean isPlayer = target instanceof Player;
		if (isPlayer && !Marks.canSnare(target)) {
			return;
		}
		int ticks = isPlayer ? HOLD_PLAYER_TICKS : mobTicks;
		if (!target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, HOLD_LEVEL), player)) {
			return;
		}
		// The hit just pushed the target away, but vines grab it instead. This also pulls it out of a jump.
		target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
		target.hurtMarked = true;
		Marks.entangle(target, ticks);
		if (isPlayer) {
			Marks.makeSnareProof(target);
		}
	}

	/** Fire burns the vines away. They last just long enough for every shot of the same Cinder Burst to count. */
	static void burn(ServerLevel level, LivingEntity target) {
		if (!target.isAlive() || Marks.snaredTicksLeft(target) <= BURN_TICKS) {
			return;
		}
		Marks.entangle(target, BURN_TICKS);
		// Ice may be holding the same target, and fire does not melt that.
		int ticks = Math.max(BURN_TICKS, Marks.frozenTicksLeft(target));
		target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, HOLD_LEVEL));
		level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.4), target.getZ(), 30, 0.4, 0.4, 0.4, 0.03);
	}
}

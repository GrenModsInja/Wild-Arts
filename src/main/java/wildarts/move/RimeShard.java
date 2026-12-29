package wildarts.move;

import net.minecraft.world.entity.player.Player;
import wildarts.ModContent;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** The flying ice from Rime Shard. */
public class RimeShard extends MoveProjectile {
	/** Levels count from zero, so this is Slowness III. */
	private static final int SLOW_LEVEL = 2;
	private static final int FREEZE_TICKS = 40;
	/** Enough Slowness to stop walking completely. */
	private static final int FREEZE_LEVEL = 9;
	private static final int MAX_AGE_TICKS = 60;
	private double shatterRadius;
	private int slowTicks;

	public RimeShard(EntityType<? extends RimeShard> type, Level level) {
		super(type, level);
	}

	public RimeShard(Level level, LivingEntity owner, ItemStack item, float damage, boolean mastered) {
		super(ModContent.RIME_SHARD, owner, level, item, damage);
		shatterRadius = mastered ? 4 : 2.5;
		slowTicks = mastered ? 120 : 80;
	}

	@Override
	protected Item getDefaultItem() {
		return ModContent.RIME_SHARD_ITEM;
	}

	@Override
	protected Move move() {
		return Moves.RIME_SHARD;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel level && getOwner() instanceof ServerPlayer player) {
			for (LivingEntity target : Targets.near(level, player, hit.getLocation(), shatterRadius)) {
				slow(level, player, target);
				Marks.frost(target, slowTicks);
				if (Combo.ready(move(), target) == Combo.FREEZE) {
					freeze(level, player, target);
				}
			}
			level.sendParticles(ParticleTypes.SNOWFLAKE, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z,
				50, shatterRadius / 3, 0.4, shatterRadius / 3, 0.05);
		}
	}

	/** Always works on mobs. Players get away half of the time, and are slowed for half as long. */
	private void slow(ServerLevel level, ServerPlayer player, LivingEntity target) {
		boolean isPlayer = target instanceof Player;
		if (!isPlayer || move().isLucky(level)) {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, isPlayer ? slowTicks / 2 : slowTicks, SLOW_LEVEL), player);
		}
	}

	/** Holds a wet target in place for a moment. Players get out sooner. */
	private static void freeze(ServerLevel level, ServerPlayer player, LivingEntity target) {
		int ticks = FREEZE_TICKS;
		if (target instanceof Player) {
			ticks /= 2;
			Marks.makeFreezeProof(target);
		}
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, FREEZE_LEVEL), player);
		Hits.celebrate(level, player, target, Combo.FREEZE);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.1, getZ(), 0, 0, 0);
		} else if (tickCount > MAX_AGE_TICKS) {
			discard();
		}
	}

	@Override
	protected double getDefaultGravity() {
		return 0.02;
	}

	@Override
	protected ParticleOptions getParticle() {
		return ParticleTypes.SNOWFLAKE;
	}

	@Override
	protected SoundEvent getHitSound() {
		return SoundEvents.PLAYER_HURT_FREEZE;
	}
}

package wildarts.move;

import wildarts.ModContent;
import wildarts.MoveEffect;
import wildarts.MoveSound;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/** One flying shot from Cinder Burst. It sets targets on fire, but never blocks. */
public class Cinder extends MoveProjectile {
	private static final float BURN_SECONDS = 3;
	private static final int MAX_AGE_TICKS = 60;

	public Cinder(EntityType<? extends Cinder> type, Level level) {
		super(type, level);
	}

	public Cinder(Level level, LivingEntity owner, ItemStack item, float damage) {
		super(ModContent.CINDER, owner, level, item, damage);
	}

	@Override
	protected Item getDefaultItem() {
		return ModContent.CINDER_ITEM;
	}

	@Override
	protected Move move() {
		return Moves.CINDER_BURST;
	}

	@Override
	protected void land(ServerLevel level, Vec3 at) {
		MoveEffect.show(level, MoveEffect.Kind.EMBERS, at, 1);
		MoveSound.CINDER_HIT.play(level, at);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (!(level() instanceof ServerLevel level) || !(hit.getEntity() instanceof LivingEntity target)) {
			return;
		}
		// Lets every shot in the burst count, despite the brief protection after a hit.
		target.damageCooldownTime = 0;
		boolean brushfire = Combo.ready(move(), target) == Combo.BRUSHFIRE;
		if (hurt(level, target)) {
			target.igniteForSeconds(BURN_SECONDS);
			if (brushfire) {
				VineSnareMove.burn(level, target);
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		if (isInWater()) {
			playSound(SoundEvents.FIRE_EXTINGUISH, 0.4F, 1.6F);
			discard();
		} else if (tickCount > MAX_AGE_TICKS) {
			discard();
		}
	}

	@Override
	protected double getDefaultGravity() {
		return 0.01;
	}

	@Override
	protected ParticleOptions getParticle() {
		return ParticleTypes.FLAME;
	}
}

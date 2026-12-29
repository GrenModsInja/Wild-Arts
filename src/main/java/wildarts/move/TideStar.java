package wildarts.move;

import net.minecraft.server.level.ServerLevel;
import wildarts.ModContent;
import wildarts.MoveEffect;
import wildarts.MoveSound;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/** The flying star from Tide Shuriken. */
public class TideStar extends MoveProjectile {
	private static final int MAX_AGE_TICKS = 60;

	public TideStar(EntityType<? extends TideStar> type, Level level) {
		super(type, level);
	}

	public TideStar(Level level, LivingEntity owner, ItemStack item, float damage) {
		super(ModContent.TIDE_STAR, owner, level, item, damage);
	}

	@Override
	protected Item getDefaultItem() {
		return ModContent.TIDE_STAR_ITEM;
	}

	@Override
	protected Move move() {
		return Moves.TIDE_SHURIKEN;
	}

	@Override
	protected void land(ServerLevel level, Vec3 at) {
		MoveEffect.show(level, MoveEffect.Kind.SPLASH, at, 1);
		MoveSound.TIDE_SPLASH.play(level, at);
	}

	/** Leaves the target soaked, ready for a combo. */
	@Override
	protected boolean hurt(ServerLevel level, LivingEntity target) {
		boolean hurt = super.hurt(level, target);
		if (hurt) {
			Marks.soak(target);
		}
		return hurt;
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		// Without this, the brief protection after a hit would block the second and third star.
		if (!level().isClientSide() && hit.getEntity() instanceof LivingEntity target) {
			target.damageCooldownTime = 0;
		}
		super.onHitEntity(hit);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount > MAX_AGE_TICKS) {
			discard();
		}
	}

	@Override
	protected double getDefaultGravity() {
		return 0.01;
	}

	@Override
	protected ParticleOptions getParticle() {
		return ParticleTypes.SPLASH;
	}
}

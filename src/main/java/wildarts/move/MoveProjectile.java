package wildarts.move;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A flying shot from a move. It breaks into particles where it lands. */
abstract class MoveProjectile extends ThrowableItemProjectile {
	private float damage;

	protected MoveProjectile(EntityType<? extends MoveProjectile> type, Level level) {
		super(type, level);
	}

	protected MoveProjectile(EntityType<? extends MoveProjectile> type, LivingEntity owner, Level level, ItemStack item, float damage) {
		super(type, owner, level);
		setItem(item);
		this.damage = damage;
	}

	/** The move this shot belongs to. */
	protected abstract Move move();

	/** What flies off where it lands. */
	protected abstract ParticleOptions getParticle();

	/** The effect and sound where it lands. */
	protected abstract void land(ServerLevel level, Vec3 at);

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel level) {
			// Tells nearby players' games to show the particles.
			level.broadcastEntityEvent(this, EntityEvent.DEATH);
			discard();
			land(level, hit.getLocation());
		}
	}

	@Override
	public void handleEntityEvent(byte event) {
		if (event == EntityEvent.DEATH) {
			for (int i = 0; i < 8; i++) {
				level().addParticle(getParticle(), getX(), getY(), getZ(), 0, 0, 0);
			}
		}
	}

	/** Returns whether the target was hurt. */
	protected boolean hurt(ServerLevel level, LivingEntity target) {
		return Hits.hurt(level, getOwner(), target, move(), damage, damageSources().thrown(this, getOwner()));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (hit.getEntity() instanceof LivingEntity target) {
			hurt(level, target);
		} else {
			// Boats, end crystals and other things that can break.
			hit.getEntity().hurt(damageSources().thrown(this, getOwner()), damage);
		}
	}
}

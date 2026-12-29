package wildarts.move;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A flying shot from a move. Minecraft's own thrown balls only do whole numbers of damage; these can do 3.5. */
abstract class MoveProjectile extends ThrowableBallProjectile {
	private float damage;

	protected MoveProjectile(EntityType<? extends MoveProjectile> type, Level level) {
		super(type, level);
	}

	protected MoveProjectile(EntityType<? extends MoveProjectile> type, LivingEntity owner, Level level, ItemStack item, float damage) {
		super(type, owner, level, item);
		this.damage = damage;
	}

	/** The move this shot belongs to. */
	protected abstract Move move();

	/** The effect and sound where it lands. */
	protected abstract void land(ServerLevel level, Vec3 at);

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel level) {
			land(level, hit.getLocation());
		}
	}

	/** Zero, because {@link #hurt} does the damage instead. */
	@Override
	protected final int getDamage(EntityHitResult hit) {
		return 0;
	}

	/** Returns whether the target was hurt. */
	protected boolean hurt(ServerLevel level, LivingEntity target) {
		return Hits.hurt(level, getOwner(), target, move(), damage, damageSources().thrown(this, getOwner()));
	}

	/** Leaves out the parent's version, which would hit again for zero and use up the target's protection. */
	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (hit.getEntity() instanceof LivingEntity target) {
			hurt(level, target);
		} else {
			// Boats, end crystals and other things that can break.
			hit.getEntity().hurtServer(level, damageSources().thrown(this, getOwner()), damage);
		}
	}
}

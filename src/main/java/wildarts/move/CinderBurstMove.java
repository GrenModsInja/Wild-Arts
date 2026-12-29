package wildarts.move;

import wildarts.DelayedActions;
import wildarts.ModContent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

/** Fires three cinders (five at level 5) one after another, like a blaze. Each one goes where the player is looking by then. */
public class CinderBurstMove extends Move {
	private static final int SHOTS = 3;
	private static final int SHOTS_MAX = 5;
	private static final int TICKS_BETWEEN = 5;
	private static final float SPEED = 1.8F;

	public CinderBurstMove() {
		super("cinder_burst", 100, 0xFF8A3D);
	}

	@Override
	public float damage(int moveLevel) {
		return moveLevel >= 3 ? 2.5F : 2;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		if (player.isUnderWater()) {
			return false;
		}
		int shots = moveLevel >= MAX_LEVEL ? SHOTS_MAX : SHOTS;
		float damage = damage(moveLevel);
		shoot(level, player, damage);
		for (int shot = 1; shot < shots; shot++) {
			DelayedActions.runLater(shot * TICKS_BETWEEN, () -> {
				// The player may have died, left or changed dimension since the first shot.
				if (player.isAlive() && !player.hasDisconnected() && player.level() == level) {
					shoot(level, player, damage);
				}
			});
		}
		return true;
	}

	private static void shoot(ServerLevel level, ServerPlayer player, float damage) {
		ItemStack item = new ItemStack(ModContent.CINDER_ITEM);
		Projectile.spawnProjectile(new Cinder(level, player, item, damage), level, item, projectile ->
			projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, SPEED, 0.5F));
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.6F, 1.2F);
	}
}

package wildarts.move;

import wildarts.ModContent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

/** Throws three water stars in a narrow fan. Level 5 adds two more at the sides. */
public class TideShurikenMove extends Move {
	private static final float[] SPREAD_DEGREES = {0, -5, 5};
	/** The extra stars fly wide, so they catch other mobs instead of all hitting the same one. */
	private static final float[] SPREAD_DEGREES_MAX = {0, -5, 5, -14, 14};
	private static final float SPEED = 2.2F;

	public TideShurikenMove() {
		super("tide_shuriken", 60, 0x3FA9F5);
	}

	@Override
	public float damage(int moveLevel) {
		return moveLevel >= 3 ? 3.5F : 3;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		ItemStack star = new ItemStack(ModContent.TIDE_STAR_ITEM);
		for (float turn : moveLevel >= MAX_LEVEL ? SPREAD_DEGREES_MAX : SPREAD_DEGREES) {
			Projectile.spawnProjectile(new TideStar(level, player, star, damage(moveLevel)), level, star, projectile ->
				projectile.shootFromRotation(player, player.getXRot(), player.getYRot() + turn, 0, SPEED, 0.3F));
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.8F, 1.5F);
		return true;
	}
}

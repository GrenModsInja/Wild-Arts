package wildarts.move;

import wildarts.ModContent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

/** Throws one ice shard that shatters and slows everything near where it lands. Level 5 reaches farther and lasts longer. */
public class RimeShardMove extends Move {
	private static final float SPEED = 2;

	public RimeShardMove() {
		super("rime_shard", 100, 0xA8E4FF);
	}

	@Override
	public float damage(int moveLevel) {
		return moveLevel >= 3 ? 6 : 5;
	}

	@Override
	public int chance() {
		return 50;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		ItemStack item = new ItemStack(ModContent.RIME_SHARD_ITEM);
		Projectile.spawnProjectile(new RimeShard(level, player, item, damage(moveLevel), moveLevel >= MAX_LEVEL), level, item, projectile ->
			projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, SPEED, 0.3F));
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 0.7F);
		return true;
	}
}

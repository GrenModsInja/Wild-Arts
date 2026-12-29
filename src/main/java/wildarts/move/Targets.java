package wildarts.move;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finds who a move may hit. Skips teammates, the player's own pets, and players when PvP is off. */
final class Targets {
	private Targets() {
	}

	static boolean canHit(ServerPlayer player, LivingEntity target) {
		return target != player && target.isAlive() && !target.isSpectator() && !target.isAlliedTo(player)
			&& !(target instanceof Player other && !player.canHarmPlayer(other));
	}

	/** Everyone the player may hit within this many blocks of a point. */
	static List<LivingEntity> near(ServerLevel level, ServerPlayer player, Vec3 center, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
			target -> canHit(player, target) && target.getBoundingBox().distanceToSqr(center) <= radius * radius);
	}
}

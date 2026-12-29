package wildarts.move;

import net.minecraft.world.entity.LivingEntity;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Launches the player where they are looking. Levels 3 and 5 go farther. */
public class GaleDashMove extends Move {
	private static final double SPREAD_RADIUS = 3;

	public GaleDashMove() {
		super("gale_dash", 80, 0xB8F2E6);
	}

	@Override
	public float damage(int moveLevel) {
		return 0;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		if (player.isPassenger()) {
			return false;
		}
		double speed = moveLevel >= MAX_LEVEL ? 2.2 : moveLevel >= 3 ? 1.8 : 1.5;
		spreadWildfire(level, player, moveLevel);
		Vec3 look = player.getLookAngle();
		// Always lift a little, so the ground does not stop the dash.
		player.setDeltaMovement(look.x * speed, Math.max(look.y * speed * 0.7, 0.25), look.z * speed);
		player.resetFallDistance();
		// Players move themselves, so the new speed has to be sent to them.
		player.connection.send(new ClientboundSetEntityMotionPacket(player));

		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 18, 0.3, 0.3, 0.3, 0.05);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.7F, 1.3F);
		return true;
	}

	/** The gust hurts burning targets nearby, and blows their fire onto others. */
	private static void spreadWildfire(ServerLevel level, ServerPlayer player, int moveLevel) {
		List<LivingEntity> burning = Targets.near(level, player, player.position(), Combo.WILDFIRE.reach()).stream()
			.filter(target -> Combo.ready(Moves.GALE_DASH, target) == Combo.WILDFIRE).toList();
		for (LivingEntity target : burning) {
			target.damageCooldownTime = 0;
			if (!target.hurtServer(level, level.damageSources().playerAttack(player), moveLevel >= 3 ? 5 : 4)) {
				continue;
			}
			Hits.celebrate(level, player, target, Combo.WILDFIRE);
			for (LivingEntity other : Targets.near(level, player, target.position(), SPREAD_RADIUS)) {
				if (Matchup.of(Moves.CINDER_BURST, other) != Matchup.NO_EFFECT) {
					other.igniteForSeconds(4);
				}
			}
			level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(), 40, 0.8, 0.4, 0.8, 0.08);
		}
	}
}

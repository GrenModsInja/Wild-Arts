package wildarts.move;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import wildarts.MoveNetworking.Callout;

/** Every move does its damage here, so matchups and combos work the same way for all of them. */
final class Hits {
	private Hits() {
	}

	/** Returns whether the target was hurt. */
	static boolean hurt(ServerLevel level, Entity attacker, LivingEntity target, Move move, float damage, DamageSource source) {
		Matchup matchup = Matchup.of(move, target);
		if (matchup == Matchup.NO_EFFECT) {
			callOut(attacker, matchup.id());
			return false;
		}
		// Rime Shard also freezes targets it did not hit, so it handles that combo itself.
		Combo combo = Combo.ready(move, target);
		boolean finishes = combo != null && combo != Combo.FREEZE;
		if (finishes) {
			// The first move's hit may have been a moment ago. Its brief protection should not spoil the combo.
			target.damageCooldownTime = 0;
		}
		if (!target.hurtServer(level, source, damage * matchup.multiplier() * (finishes ? combo.damage(target) : 1))) {
			return false;
		}
		if (matchup != Matchup.NORMAL) {
			callOut(attacker, matchup.id());
		}
		if (finishes) {
			celebrate(level, attacker, target, combo);
		}
		return true;
	}

	/** The name on the player's screen, sparks on the target, and a sound. */
	static void celebrate(ServerLevel level, Entity attacker, LivingEntity target, Combo combo) {
		callOut(attacker, combo.id());
		level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 25, 0.3, 0.4, 0.3, 0.4);
		level.playSound(null, target.getX(), target.getY(), target.getZ(),
			SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, 0.8F);
	}

	static void callOut(Entity attacker, String id) {
		if (attacker instanceof ServerPlayer player && ServerPlayNetworking.canSend(player, Callout.TYPE)) {
			ServerPlayNetworking.send(player, new Callout(id));
		}
	}
}

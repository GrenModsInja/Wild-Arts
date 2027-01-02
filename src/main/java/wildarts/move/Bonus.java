package wildarts.move;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Lucky extras. Combos never depend on them, so a combo always works when the player does it right. */
public enum Bonus {
	/** Slowness VI for a second: almost too slow to walk. */
	PARALYZED("paralyzed", Moves.ARC_BOLT, MobEffects.MOVEMENT_SLOWDOWN, 5, 20, ParticleTypes.ELECTRIC_SPARK),
	/** Weakness for three seconds, which makes punches, bites and sword hits do less damage. */
	DAZED("dazed", Moves.QUAKE_STOMP, MobEffects.WEAKNESS, 0, 60, ParticleTypes.CRIT);

	private final String id;
	private final Move move;
	private final Holder<MobEffect> effect;
	private final int effectLevel;
	private final int ticks;
	private final ParticleOptions particle;

	Bonus(String id, Move move, Holder<MobEffect> effect, int effectLevel, int ticks, ParticleOptions particle) {
		this.id = id;
		this.move = move;
		this.effect = effect;
		this.effectLevel = effectLevel;
		this.ticks = ticks;
		this.particle = particle;
	}

	/** Call this after the move hurt the target. Does nothing most of the time. */
	void tryOn(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
		if (!target.isAlive() || !move.isLucky(level) || this == PARALYZED && !Marks.canParalyze(target)) {
			return;
		}
		if (!target.addEffect(new MobEffectInstance(effect, ticks, effectLevel), attacker)) {
			return;
		}
		if (this == PARALYZED && target instanceof Player) {
			Marks.makeParalysisProof(target);
		}
		Hits.callOut(attacker, id);
		level.sendParticles(particle, target.getX(), target.getY(0.8), target.getZ(), 20, 0.3, 0.4, 0.3, 0.1);
	}

	public String id() {
		return id;
	}

	public int color() {
		return move.color();
	}
}

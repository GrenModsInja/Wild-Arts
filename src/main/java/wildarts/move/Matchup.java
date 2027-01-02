package wildarts.move;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import wildarts.WildArts;

/**
 * How well a move works on a kind of mob. The mobs are listed in data/wildarts/tags/entity_type,
 * where data packs can add mobs from other mods. Works on both the server and a player's game.
 */
public enum Matchup {
	STRONG("strong", 1.5F, 0x7CFF6B),
	NORMAL("normal", 1, 0xFFFFFF),
	RESISTED("resisted", 0.5F, 0xFF8A70),
	NO_EFFECT("no_effect", 0, 0xA0A0A0);

	private final String id;
	private final float multiplier;
	private final int color;

	Matchup(String id, float multiplier, int color) {
		this.id = id;
		this.multiplier = multiplier;
		this.color = color;
	}

	public static Matchup of(Move move, LivingEntity target) {
		if (!move.hurts()) {
			return NORMAL;
		}
		if (move == Moves.CINDER_BURST && (target.fireImmune() || target.hasEffect(MobEffects.FIRE_RESISTANCE))) {
			return NO_EFFECT;
		}
		// Asking the mob itself covers other mods' mobs that water hurts.
		if (target.getType().is(tag("strong", move)) || move == Moves.TIDE_SHURIKEN && target.isSensitiveToWater()) {
			return STRONG;
		}
		return target.getType().is(tag("resisted", move)) ? RESISTED : NORMAL;
	}

	private static TagKey<EntityType<?>> tag(String kind, Move move) {
		return TagKey.create(Registries.ENTITY_TYPE, WildArts.id(kind + "/" + move.id()));
	}

	public String id() {
		return id;
	}

	public float multiplier() {
		return multiplier;
	}

	public int color() {
		return color;
	}
}

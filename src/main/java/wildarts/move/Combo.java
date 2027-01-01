package wildarts.move;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** One move sets a target up, and a second one finishes the combo. Works on both the server and a player's game. */
public record Combo(String id, Move first, Move second, Predicate<LivingEntity> setUp, double reach) {
	/** Extra damage for the combos that hit harder. */
	public static final float DAMAGE = 1.5F;
	private static final double ANY_REACH = 64;

	public static final Combo SURGE = new Combo("surge", Moves.TIDE_SHURIKEN, Moves.ARC_BOLT, Marks::isWet, ANY_REACH);
	public static final Combo FREEZE = new Combo("freeze", Moves.TIDE_SHURIKEN, Moves.RIME_SHARD, Marks::canFreeze, ANY_REACH);
	public static final Combo SHATTER = new Combo("shatter", Moves.RIME_SHARD, Moves.QUAKE_STOMP, Marks::isFrosted, 4.5);
	/** Reaches far, because Cinder Burst pushes its target about four blocks away. */
	public static final Combo WILDFIRE = new Combo("wildfire", Moves.CINDER_BURST, Moves.GALE_DASH, LivingEntity::isOnFire, 7);

	/** Holds mobs longer. Players would hate that, so they are hurt more instead. */
	public static final Combo OVERGROWTH = new Combo("overgrowth", Moves.TIDE_SHURIKEN, Moves.VINE_SNARE,
		target -> Marks.isWet(target) && VineSnareMove.canReach(target), VineSnareMove.RANGE);

	/** Hits harder, but burns the vines away. Fire does nothing to fireproof targets, or to the vines on them. */
	public static final Combo BRUSHFIRE = new Combo("brushfire", Moves.VINE_SNARE, Moves.CINDER_BURST,
		target -> Marks.isSnared(target) && Matchup.of(Moves.CINDER_BURST, target) != Matchup.NO_EFFECT, ANY_REACH);

	public static final List<Combo> ALL = List.of(SURGE, FREEZE, SHATTER, WILDFIRE, OVERGROWTH, BRUSHFIRE);

	/** The combo this move would finish on this target right now, or null. */
	public static Combo ready(Move move, LivingEntity target) {
		for (Combo combo : ALL) {
			if (combo.second == move && combo.setUp.test(target)) {
				return combo;
			}
		}
		return null;
	}

	/** The combo with this ID, or null. */
	public static Combo get(String id) {
		return ALL.stream().filter(combo -> combo.id.equals(id)).findFirst().orElse(null);
	}

	/** What this combo multiplies the second move's damage by. */
	float damage(LivingEntity target) {
		return this == FREEZE || this == OVERGROWTH && !(target instanceof Player) ? 1 : DAMAGE;
	}

	public boolean uses(Move move) {
		return first == move || second == move;
	}

	/** Whether this server has both moves turned on. */
	public boolean enabled() {
		return first.enabled() && second.enabled();
	}

	public Component displayName() {
		return Component.translatable("combo.wildarts." + id);
	}

	public Component description() {
		return Component.translatable("combo.wildarts." + id + ".description");
	}

	public int color() {
		return second.color();
	}
}

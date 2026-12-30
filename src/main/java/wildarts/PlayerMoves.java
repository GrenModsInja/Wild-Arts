package wildarts;

import wildarts.move.Move;
import java.util.HashMap;
import java.util.Map;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The moves a player has learned, the four they have equipped, and how many extra scrolls went into each move.
 * Never changes; edits make a copy.
 */
public record PlayerMoves(List<String> learned, List<String> slots, Map<String, Integer> extraScrolls) {
	public static final int SLOT_COUNT = 4;
	/** Marks a slot with no move. */
	public static final String EMPTY_SLOT = "";
	public static final PlayerMoves NONE = new PlayerMoves(List.of(), List.of(), Map.of());

	public static final Codec<PlayerMoves> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.STRING.listOf().fieldOf("learned").forGetter(PlayerMoves::learned),
		Codec.STRING.listOf().fieldOf("slots").forGetter(PlayerMoves::slots),
		// Missing in worlds from before moves had levels.
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("extra_scrolls", Map.of()).forGetter(PlayerMoves::extraScrolls)
	).apply(instance, PlayerMoves::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, PlayerMoves> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), PlayerMoves::learned,
		ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), PlayerMoves::slots,
		ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), PlayerMoves::extraScrolls,
		PlayerMoves::new);

	public PlayerMoves {
		learned = List.copyOf(learned);
		extraScrolls = Map.copyOf(extraScrolls);
		// Saved data could have the wrong number of slots, so always make it exactly four.
		List<String> fixed = new ArrayList<>(slots.subList(0, Math.min(slots.size(), SLOT_COUNT)));
		while (fixed.size() < SLOT_COUNT) {
			fixed.add(EMPTY_SLOT);
		}
		slots = List.copyOf(fixed);
	}

	public boolean knows(String move) {
		return learned.contains(move);
	}

	/** Adds a move, and equips it if a slot is free. */
	public PlayerMoves learn(String move) {
		if (knows(move)) {
			return this;
		}
		List<String> newLearned = new ArrayList<>(learned);
		newLearned.add(move);
		PlayerMoves result = new PlayerMoves(newLearned, slots, extraScrolls);
		int free = slots.indexOf(EMPTY_SLOT);
		return free < 0 ? result : result.equip(free, move);
	}

	/** From 1 to {@link Move#MAX_LEVEL}, or 0 if the move is not learned. */
	public int level(String move) {
		if (!knows(move)) {
			return 0;
		}
		int level = 1;
		int left = extraScrolls.getOrDefault(move, 0);
		while (level < Move.MAX_LEVEL && left >= ServerSettings.toLevelUp(level)) {
			left -= ServerSettings.toLevelUp(level);
			level++;
		}
		return level;
	}

	/** How many scrolls have already gone toward the next level. */
	public int progress(String move) {
		int left = extraScrolls.getOrDefault(move, 0);
		for (int level = 1; level < level(move); level++) {
			left -= ServerSettings.toLevelUp(level);
		}
		return left;
	}

	/** Puts one more scroll into a move the player already knows. */
	public PlayerMoves addScroll(String move) {
		if (!knows(move) || level(move) == Move.MAX_LEVEL) {
			return this;
		}
		Map<String, Integer> scrolls = new HashMap<>(extraScrolls);
		scrolls.merge(move, 1, Integer::sum);
		return new PlayerMoves(learned, slots, scrolls);
	}

	/** Puts a move in a slot. If it is already in another slot, the two slots trade places. */
	public PlayerMoves equip(int slot, String move) {
		List<String> newSlots = new ArrayList<>(slots);
		int current = move.equals(EMPTY_SLOT) ? -1 : newSlots.indexOf(move);
		if (current >= 0) {
			Collections.swap(newSlots, current, slot);
		} else {
			newSlots.set(slot, move);
		}
		return new PlayerMoves(learned, newSlots, extraScrolls);
	}
}

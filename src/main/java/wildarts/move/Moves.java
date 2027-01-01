package wildarts.move;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Every move in the mod. Add a new one here and it gets a scroll automatically. */
public final class Moves {
	private static final Map<String, Move> ALL = new LinkedHashMap<>();

	public static final Move TIDE_SHURIKEN = add(new TideShurikenMove());
	public static final Move GALE_DASH = add(new GaleDashMove());
	public static final Move QUAKE_STOMP = add(new QuakeStompMove());
	public static final Move CINDER_BURST = add(new CinderBurstMove());
	public static final Move RIME_SHARD = add(new RimeShardMove());
	public static final Move ARC_BOLT = add(new ArcBoltMove());
	public static final Move VINE_SNARE = add(new VineSnareMove());
	public static final Move SHADOW_STEP = add(new ShadowStepMove());

	private Moves() {
	}

	private static Move add(Move move) {
		ALL.put(move.id(), move);
		return move;
	}

	/** Loads this class, which creates the moves above. */
	public static void register() {
	}

	/** The move with this id, or null. */
	public static Move get(String id) {
		return ALL.get(id);
	}

	public static Collection<Move> all() {
		return Collections.unmodifiableCollection(ALL.values());
	}
}

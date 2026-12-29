package wildarts;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** Runs parts of a move a little later, for moves that take more than one moment. Server thread only. */
public final class DelayedActions {
	private static final List<Waiting> WAITING = new ArrayList<>();

	private static final class Waiting {
		private int ticksLeft;
		private final Runnable action;

		private Waiting(int ticksLeft, Runnable action) {
			this.ticksLeft = ticksLeft;
			this.action = action;
		}
	}

	private DelayedActions() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			List<Waiting> ready = new ArrayList<>();
			WAITING.removeIf(waiting -> --waiting.ticksLeft <= 0 && ready.add(waiting));
			ready.forEach(waiting -> waiting.action.run());
		});
		// Otherwise, leaving a world mid-move would finish the move in the next world.
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
	}

	public static void runLater(int ticks, Runnable action) {
		WAITING.add(new Waiting(ticks, action));
	}
}

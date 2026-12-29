package wildarts.client.effect;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Shows Minecraft's mining cracks on the ground for a moment. The blocks themselves are never touched. */
final class GroundCracks {
	/** Real mining uses the ID of the one who mines, which is never negative. */
	private static int nextId = -1_000_000;
	private static final int LAST_TICKS = 50;

	private record Crack(int id, BlockPos pos, int stage, int from, int until) {
	}

	private final List<Crack> cracks = new ArrayList<>();
	private int time;

	void add(ClientLevel level, Vec3 center, double radius, int count) {
		RandomSource random = level.getRandom();
		List<BlockPos> used = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			// The square root spreads them evenly instead of crowding the middle.
			double distance = Math.sqrt(random.nextDouble()) * radius;
			double angle = random.nextDouble() * Math.PI * 2;
			BlockPos pos = Ground.block(level, center.x + Math.cos(angle) * distance, center.y, center.z + Math.sin(angle) * distance);
			if (pos == null || used.contains(pos)) {
				continue;
			}
			used.add(pos);
			int start = time + 1 + (int) (distance / 1.2);
			cracks.add(new Crack(nextId--, pos, Math.clamp(8 - (int) (distance / radius * 5), 2, 8), start,
				start + LAST_TICKS + random.nextInt(20)));
		}
	}

	void tick(ClientLevel level) {
		time++;
		cracks.removeIf(crack -> {
			if (time == crack.from()) {
				level.destroyBlockProgress(crack.id(), crack.pos(), crack.stage());
			} else if (time >= crack.until()) {
				level.destroyBlockProgress(crack.id(), crack.pos(), -1);
				return true;
			}
			return false;
		});
	}

	int count() {
		return cracks.size();
	}

	void forget() {
		cracks.clear();
	}
}

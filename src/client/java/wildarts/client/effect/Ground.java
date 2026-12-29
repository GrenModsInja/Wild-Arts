package wildarts.client.effect;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Finds the ground near a height, so effects follow slopes and steps. */
final class Ground {
	private static final double UP = 1.6;
	private static final int DOWN = 3;

	private Ground() {
	}

	/** The block to stand on here, or null if there is a wall or a drop. */
	static BlockPos block(Level level, double x, double y, double z) {
		BlockPos start = BlockPos.containing(x, y + UP, z);
		for (int down = 0; down <= DOWN + 1; down++) {
			BlockPos pos = start.below(down);
			VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
			if (!shape.isEmpty()) {
				return top(level, pos) <= y + UP ? pos : null;
			}
		}
		return null;
	}

	static double top(Level level, BlockPos pos) {
		return pos.getY() + level.getBlockState(pos).getCollisionShape(level, pos).max(Direction.Axis.Y);
	}
}

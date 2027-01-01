package wildarts.test;

import wildarts.client.MoveScreen;
import com.mojang.blaze3d.platform.InputConstants;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.move.Move;
import wildarts.move.Moves;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Tries every move on natural ground in a normal world, and takes the mod page screenshots there. */
public class NormalWorldTest extends MoveTest {
	/** Somewhere open and fairly level, and the way to look. */
	private record Spot(ServerLevel level, BlockPos feet, Direction facing) {
	}

	private Spot spot;

	@Override
	protected void play() {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
			.adjustSettings(settings -> {
				settings.setSeed("elemental moves");
				settings.setAllowCommands(true);
			}).create()) {
			this.world = world;
			context.getInput().resizeWindow(1920, 1080);
			context.runOnClient(minecraft -> minecraft.options.gamma().set(1.0));
			context.waitTicks(40);
			for (String setup : List.of("gamerule minecraft:send_command_feedback false", "gamemode survival @p", "difficulty normal", "gamerule minecraft:spawn_mobs false",
				"gamerule minecraft:advance_time false", "gamerule minecraft:advance_weather false",
				"gamerule minecraft:show_advancement_messages false", "weather clear",
				"effect give @p minecraft:resistance infinite 4 true")) {
				command(setup);
			}

			go(Level.OVERWORLD, "beach", 12800);
			fight(Moves.TIDE_SHURIKEN, "drowned", 7, 0);
			check(hurt() == 1, "Tide Shuriken missed on a beach");

			go(Level.OVERWORLD, "plains", 6000);
			fight(Moves.QUAKE_STOMP, "vindicator", 3, 2);
			check(hurt() == 3, "Quake Stomp only hurt " + hurt() + " of 3");

			go(Level.OVERWORLD, "meadow", 1500);
			dash();
			menuPictures();

			go(Level.OVERWORLD, "snowy_plains", 12800);
			fight(Moves.RIME_SHARD, "stray", 7, 2);
			check(count(MobEffects.SLOWNESS) == 3, "Rime Shard only slowed " + count(MobEffects.SLOWNESS) + " of 3");

			go(Level.OVERWORLD, "savanna", 14500);
			fight(Moves.ARC_BOLT, "zombie", 7, 3);
			check(hurt() == 3, "Arc Bolt only hurt " + hurt() + " of 3");

			go(Level.OVERWORLD, "plains", 9000);
			fight(Moves.VINE_SNARE, "pillager", 6, 0);
			check(hurt() == 1 && count(MobEffects.SLOWNESS) == 1, "Vine Snare missed on natural ground");

			go(Level.OVERWORLD, "plains", 13500);
			var before = server(player -> player.position());
			fight(Moves.SHADOW_STEP, "witch", 5, 0);
			check(hurt() == 1 && server(player -> player.position().distanceTo(before)) > 5, "Shadow Step missed on natural ground");

			go(Level.NETHER, "nether_wastes", 6000);
			fight(Moves.CINDER_BURST, "hoglin", 7, 0);
			check(hurt() == 1, "Cinder Burst missed in the Nether");

			underwater();
		}
	}

	/** Finds a level clearing in a biome, and moves the player there. */
	private void go(net.minecraft.resources.ResourceKey<Level> dimension, String biome, int time) {
		command("kill @e[tag=target]");
		command("time set " + time);
		spot = server(player -> {
			ServerLevel level = player.level().getServer().getLevel(dimension);
			Identifier id = Identifier.withDefaultNamespace(biome);
			var found = level.findClosestBiome3d(holder -> holder.is(id), new BlockPos(0, 64, 0), 6400, 32, 64);
			check(found != null, "No " + biome + " nearby");
			return findSpot(level, found.getFirst(), id);
		});
		check(spot != null, "No open spot in " + biome);
		BlockPos feet = spot.feet();
		command("execute in " + dimension.identifier() + " run tp @p " + (feet.getX() + 0.5) + " " + feet.getY() + " "
			+ (feet.getZ() + 0.5) + " " + spot.facing().toYRot() + " 4");
		context.waitTicks(20);
		world.getConnection().waitForChunksDownload();
		world.getConnection().waitForChunksRender();
		context.waitTicks(20);
	}

	private static Spot findSpot(ServerLevel level, BlockPos center, Identifier biome) {
		Spot best = null;
		int bestScore = Integer.MAX_VALUE;
		for (int dx = -48; dx <= 48; dx += 6) {
			for (int dz = -48; dz <= 48; dz += 6) {
				BlockPos feet = ground(level, center.offset(dx, 0, dz), center.getY());
				if (feet == null || !level.getBiome(feet).is(biome)) {
					continue;
				}
				for (Direction facing : Direction.Plane.HORIZONTAL) {
					int score = roughness(level, feet, facing);
					if (score < bestScore) {
						bestScore = score;
						best = new Spot(level, feet, facing);
					}
				}
			}
		}
		return best;
	}

	/** How uneven the 7 by 10 area in front is. Bigger is worse, and the largest number means blocked. */
	private static int roughness(ServerLevel level, BlockPos feet, Direction facing) {
		int score = 0;
		for (int ahead = 0; ahead <= 9; ahead++) {
			for (int side = -3; side <= 3; side++) {
				BlockPos column = feet.relative(facing, ahead).relative(facing.getClockWise(), side);
				BlockPos ground = ground(level, column, feet.getY());
				if (ground == null || Math.abs(ground.getY() - feet.getY()) > 1) {
					return Integer.MAX_VALUE;
				}
				score += Math.abs(ground.getY() - feet.getY());
			}
		}
		return score;
	}

	/** The open block just above dry ground near a height, or null. */
	private static BlockPos ground(ServerLevel level, BlockPos column, int nearY) {
		int top = level.dimension() == Level.NETHER ? Math.min(nearY + 24, 110)
			: level.getChunk(column).getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX() & 15, column.getZ() & 15) + 1;
		int bottom = level.dimension() == Level.NETHER ? 32 : top - 2;
		for (int y = top; y >= bottom; y--) {
			BlockPos feet = column.atY(y);
			BlockState below = level.getBlockState(feet.below());
			if (below.isFaceSturdy(level, feet.below(), Direction.UP) && open(level, feet) && open(level, feet.above())
				&& open(level, feet.above(2))) {
				return feet;
			}
		}
		return null;
	}

	private static boolean open(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
	}

	/** Puts one mob ahead (or three, if side is not 0), uses the move on them, and takes pictures. */
	private void fight(Move move, String mob, int ahead, int side) {
		for (int offset : side == 0 ? new int[] {0} : new int[] {0, -side, side}) {
			BlockPos column = spot.feet().relative(spot.facing(), ahead).relative(spot.facing().getClockWise(), offset);
			BlockPos feet = server(player -> ground(spot.level(), column, spot.feet().getY()));
			command("execute in " + spot.level().dimension().identifier() + " run summon minecraft:" + mob + " "
				+ (feet.getX() + 0.5) + " " + feet.getY() + " " + (feet.getZ() + 0.5)
				+ " {NoAI:1b,OnGround:1b,PersistenceRequired:1b,Tags:[\"target\"],Rotation:[" + spot.facing().getOpposite().toYRot() + "f,0f]}");
		}
		equip(move);
		// Aim at the middle mob's chest, since the ground is not perfectly level.
		command("execute as @p at @s anchored eyes facing entity @e[tag=target,limit=1,sort=nearest] eyes run tp @s ~ ~ ~ ~ ~3");
		boolean fromBehind = move == Moves.QUAKE_STOMP;
		if (fromBehind) {
			command("execute as @p at @s run tp @s ~ ~ ~ ~ 25");
		}
		context.runOnClient(minecraft -> minecraft.options.setCameraType(
			fromBehind ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
		context.waitTicks(10);
		context.getInput().pressKey(InputConstants.KEY_V);
		for (int shot = 1; shot <= 4; shot++) {
			context.waitTick();
			picture(move.id() + "_" + shot);
		}
		context.waitTicks(16);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private void dash() {
		equip(Moves.GALE_DASH);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(10);
		var before = server(player -> player.position());
		context.getInput().pressKey(InputConstants.KEY_V);
		for (int shot = 1; shot <= 4; shot++) {
			context.waitTicks(2);
			picture("gale_dash_" + shot);
		}
		context.waitTicks(20);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		check(server(player -> player.position().distanceTo(before)) > 4, "Gale Dash barely moved on natural ground");
	}

	/** Water should stop fire, but not the water stars. */
	private void underwater() {
		command("kill @e[tag=target]");
		BlockPos deep = server(player -> {
			ServerLevel level = player.level().getServer().overworld();
			BlockPos ocean = level.findClosestBiome3d(holder -> holder.is(Identifier.withDefaultNamespace("deep_ocean")),
				new BlockPos(0, 64, 0), 6400, 32, 64).getFirst();
			return ocean.atY(52);
		});
		command("effect give @p minecraft:water_breathing infinite 0 true");
		command("execute in minecraft:overworld run tp @p " + deep.getX() + " " + deep.getY() + " " + deep.getZ() + " 0 0");
		context.waitTicks(40);
		check(server(player -> player.isUnderWater()), "The ocean test is not underwater");
		equip(Moves.CINDER_BURST);
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(10);
		check(server(player -> PlayerData.cooldownLeft(player, Moves.CINDER_BURST)) == 0, "Cinder Burst worked underwater");

		equip(Moves.TIDE_SHURIKEN);
		command("execute as @p at @s run tp @s ~ ~ ~ 0 0");
		command("execute at @p run summon minecraft:drowned ~ ~ ~4 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:[\"target\"]}");
		context.waitTicks(3);
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(15);
		check(hurt() == 1, "Tide Shuriken did not work underwater");
	}

	/** The move menu, for the mod page. */
	private void menuPictures() {
		context.waitTicks(110);
		equip(Moves.TIDE_SHURIKEN);
		// A mix of stars, as if someone had been playing for a while.
		server(player -> {
			PlayerMoves all = PlayerData.moves(player);
			int stars = Move.MAX_LEVEL;
			for (Move move : Moves.all()) {
				while (all.level(move.id()) < stars) {
					all = all.addScroll(move.id());
				}
				stars = Math.max(1, stars - 1);
			}
			player.setAttached(PlayerData.MOVES, all);
			return null;
		});
		context.waitTicks(5);
		context.getInput().pressKey(InputConstants.KEY_K);
		context.waitForScreen(MoveScreen.class);
		context.waitTicks(15);
		context.getInput().setCursorPos(1920 * 0.68, 1080 * 0.35);
		context.waitTicks(10);
		picture("menu");
		context.clickScreenButton("screen.wildarts.guide");
		context.waitTicks(5);
		picture("combos");
		press(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		press(InputConstants.KEY_ESCAPE);
		context.setScreen(() -> null);
		context.waitTicks(5);
	}

	private void equip(Move move) {
		server(player -> {
			PlayerMoves all = PlayerMoves.NONE;
			for (Move known : Moves.all()) {
				all = all.learn(known.id());
			}
			player.setAttached(PlayerData.MOVES, all.equip(0, move.id()));
			player.removeAttached(PlayerData.COOLDOWNS);
			return null;
		});
		context.waitTicks(5);
	}

	private void picture(String name) {
		context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix()
			.withDestinationDir(Path.of(System.getProperty("wildarts.pictures"))));
	}

	private List<LivingEntity> targets() {
		return server(player -> player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(40), entity -> entity.entityTags().contains("target")));
	}

	private int hurt() {
		return (int) targets().stream().filter(target -> target.getHealth() < target.getMaxHealth()).count();
	}

	private int count(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
		return (int) targets().stream().filter(target -> target.hasEffect(effect)).count();
	}
}

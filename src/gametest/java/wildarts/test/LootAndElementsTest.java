package wildarts.test;

import com.mojang.blaze3d.platform.InputConstants;
import wildarts.WildArts;
import wildarts.ModContent;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.ScrollLoot;
import wildarts.ServerSettings;
import wildarts.ServerSettings.MoveSettings;
import wildarts.move.Marks;
import wildarts.move.Move;
import wildarts.move.Moves;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Recipes, drop rates, and the fire, ice and lightning moves. */
public class LootAndElementsTest extends MoveTest {
	@Override
	protected void play() {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			prepare(world);
			recipesLoad();
			scrollsDropAtTheRightRate(1, 0);
			cinderBurstBurnsButNotBlazes();
			rimeShardSlowsAGroup();
			arcBoltJumps();
			vineSnareHolds();
			shadowStepLandsBehind();
			shadowStepStaysSafe();
			turnedOffMovesCantBeFound();
			dropRateChangesLoot();
		}
	}

	private void equipFirst(Move move) {
		server(player -> {
			player.setAttached(PlayerData.MOVES, PlayerMoves.NONE.learn(move.id()));
			return null;
		});
		context.waitTicks(5);
	}

	private void summonThree() {
		for (String x : List.of("~", "~1.8", "~-1.8")) {
			command("execute at @p run summon minecraft:husk " + x + " ~ ~6 {NoAI:1b,Tags:[\"target\"]}");
		}
		context.waitTicks(8);
	}

	/** How many husks from summonThree pass a test. */
	private long count(Predicate<LivingEntity> test) {
		return server(player -> player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(30), entity -> entity.entityTags().contains("target"))
			.stream().filter(test).count());
	}

	private void rimeShardSlowsAGroup() {
		equipFirst(Moves.RIME_SHARD);
		summonThree();
		press(InputConstants.KEY_V);
		context.waitTicks(6);
		context.takeScreenshot("rime_shard");
		context.waitTicks(4);
		check(count(husk -> husk.hasEffect(MobEffects.SLOWNESS)) == 3, "The shard should slow all three husks");
		check(count(husk -> husk.getHealth() < 20) == 1, "The shard should only hurt the husk it hits");
		check(server(player -> !player.hasEffect(MobEffects.SLOWNESS)), "The shard slowed its own player");
		command("kill @e[tag=target]");
		context.waitTicks(25);
	}

	private void arcBoltJumps() {
		equipFirst(Moves.ARC_BOLT);
		summonThree();
		press(InputConstants.KEY_V);
		context.waitTicks(2);
		context.takeScreenshot("arc_bolt");
		context.waitTicks(4);
		check(count(husk -> husk.getHealth() < 20) == 3, "The bolt should hurt all three husks");
		check(count(husk -> husk.getHealth() < 16) == 1, "The first husk should take the most damage");
		command("kill @e[tag=target]");
	}

	/** A zombie that wants to reach the player can't move for three seconds, and then it can. One flying high up is only hurt. */
	private void vineSnareHolds() {
		command("time set midnight");
		context.waitTicks(20);
		equipFirst(Moves.VINE_SNARE);
		command("execute at @p run summon minecraft:zombie ~ ~ ~8 {Tags:[\"target\"],Rotation:[180f,0f]}");
		context.waitTicks(10);
		double held = targetZ();
		press(InputConstants.KEY_V);
		context.waitTicks(10);
		check(count(Marks::isSnared) == 1, "The vines missed the zombie");
		check(targetHealth() < 20, "The vines did not hurt the zombie");
		context.takeScreenshot("vine_snare");
		context.waitTicks(42);
		check(Math.abs(targetZ() - held) < 0.5, "The zombie moved " + Math.abs(targetZ() - held) + " blocks while it was held");
		context.waitTicks(40);
		check(count(Marks::isSnared) == 0, "The vines never let go");
		check(Math.abs(targetZ() - held) > 1, "The zombie did not walk on after the vines let go");
		command("kill @e[tag=target]");
		context.waitTicks(100);

		command("execute at @p run summon minecraft:husk ~ ~4 ~5 {NoAI:1b,NoGravity:1b,Tags:[\"target\"]}");
		command("execute as @p at @s run tp @s ~ ~ ~ 0 -40");
		context.waitTicks(8);
		press(InputConstants.KEY_V);
		context.waitTicks(5);
		check(targetHealth() < 20 && count(Marks::isSnared) == 0, "Vines held something high in the air, or missed it");
		command("kill @e[tag=target]");
		command("execute as @p at @s run tp @s ~ ~ ~ 0 0");
		command("time set day");
		context.waitTicks(25);
	}

	/** Comes out at its back, facing it, and hits it once. */
	private void shadowStepLandsBehind() {
		equipFirst(Moves.SHADOW_STEP);
		Vec3 start = server(player -> player.position());
		Vec3 landed = stepBehind(start, () -> context.takeScreenshot("shadow_step"));
		check(landed.z > 7 && landed.z < 7.6 && Math.abs(landed.x) < 0.1 && Math.abs(landed.y) < 0.1, "Landed at " + landed);
		check(server(player -> Math.abs(Mth.wrapDegrees(player.getYRot() - 180)) < 2), "The player does not face the target");
		// Five, less the armor of a husk.
		check(targetHealth() < 15.6 && targetHealth() >= 15, "Shadow Step left the husk at " + targetHealth());
		check(server(player -> !player.hasEffect(MobEffects.INVISIBILITY)), "One star should not hide the player");
		command("kill @e[tag=target]");

		// With no one there, nothing happens, and there is nothing to wait for.
		goTo(start);
		check(!steps(), "Shadow Step worked with no target");
	}

	/** Never into or through walls, into lava, off a cliff, or up into the air. */
	private void shadowStepStaysSafe() {
		Vec3 start = server(player -> player.position());

		command("execute at @p run fill ~-5 ~ ~7 ~5 ~4 ~7 minecraft:stone");
		Vec3 landed = stepBehind(start, () -> {});
		check(landed.z < 6.8 && landed.z > 5 && Math.abs(landed.x) > 0.5, "With a wall behind the target, landed at " + landed);
		cleanUp(start);

		command("execute at @p run fill ~-5 ~-1 ~7 ~5 ~-1 ~9 minecraft:lava");
		landed = stepBehind(start, () -> {});
		check(landed.z < 6.8 && server(player -> !player.isInLava() && !player.isOnFire()), "With lava behind the target, landed at " + landed);
		cleanUp(start);

		command("execute at @p run fill ~-5 ~-4 ~7 ~5 ~-1 ~12 minecraft:air");
		landed = stepBehind(start, () -> {});
		check(landed.z < 6.9 && Math.abs(landed.y) < 0.1, "With a cliff behind the target, landed at " + landed);
		cleanUp(start);

		// A step down is fine.
		command("execute at @p run fill ~-5 ~-1 ~7 ~5 ~-1 ~12 minecraft:air");
		landed = stepBehind(start, () -> {});
		check(landed.z > 7 && landed.y < -0.9 && landed.y > -1.1, "With a step down behind the target, landed at " + landed);
		cleanUp(start);

		for (String box : List.of("~-1 ~ ~7 ~1 ~2 ~7", "~-1 ~ ~6 ~-1 ~2 ~6", "~1 ~ ~6 ~1 ~2 ~6")) {
			command("execute at @p run fill " + box + " minecraft:stone");
		}
		summonFacing("~ ~ ~6", "");
		check(!steps() && targetHealth() == 20, "Shadow Step worked on a target with no room around it");
		cleanUp(start);

		command("execute as @p at @s run tp @s ~ ~ ~ 0 -40");
		summonFacing("~ ~5 ~6", ",NoGravity:1b");
		check(!steps() && targetHealth() == 20, "Shadow Step left the player in the air");
		cleanUp(start);
		context.waitTicks(20);
	}

	private void summonFacing(String where, String more) {
		command("execute at @p run summon minecraft:husk " + where + " {NoAI:1b,Rotation:[180f,0f],Tags:[\"target\"]" + more + "}");
		context.waitTicks(8);
	}

	/** Uses the move on a husk six blocks ahead that looks at the player. Returns where the player came out, seen from the start. */
	private Vec3 stepBehind(Vec3 start, Runnable picture) {
		summonFacing("~ ~ ~6", "");
		press(InputConstants.KEY_V);
		context.waitTicks(3);
		picture.run();
		context.waitTicks(4);
		check(server(player -> PlayerData.cooldownLeft(player, Moves.SHADOW_STEP)) > 0, "Shadow Step was never used");
		return server(player -> player.position()).subtract(start);
	}

	/** Whether the move does anything. */
	private boolean steps() {
		Vec3 before = server(player -> player.position());
		press(InputConstants.KEY_V);
		context.waitTicks(5);
		return server(player -> PlayerData.cooldownLeft(player, Moves.SHADOW_STEP)) > 0
			|| server(player -> player.position()).distanceTo(before) > 0.1;
	}

	private void cleanUp(Vec3 start) {
		command("kill @e[tag=target]");
		goTo(start);
		command("execute at @p run fill ~-12 ~ ~-12 ~12 ~6 ~12 minecraft:air");
		command("execute at @p run fill ~-12 ~-4 ~-12 ~12 ~-1 ~12 minecraft:stone");
		context.waitTicks(25);
	}

	private void goTo(Vec3 start) {
		server(player -> {
			player.removeAttached(PlayerData.COOLDOWNS);
			return player.teleportTo(player.level(), start.x, start.y, start.z, java.util.Set.of(), 0, 0, true);
		});
		context.waitTicks(5);
	}

	private double targetZ() {
		return server(player -> player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(30), entity -> entity.entityTags().contains("target")).getFirst().getZ());
	}

	private void cinderBurstBurnsButNotBlazes() {
		equipFirst(Moves.CINDER_BURST);
		command("execute at @p run summon minecraft:husk ~ ~ ~4 {NoAI:1b,Tags:[\"target\"]}");
		context.waitTicks(8);
		press(InputConstants.KEY_V);
		context.waitTicks(3);
		context.takeScreenshot("cinder_burst");
		context.waitTicks(15);
		// Three shots of 2, less armor, plus at most a little burning.
		float lost = 20 - targetHealth();
		check(lost > 5 && lost <= 8, "Expected three burning shots, but the damage was " + lost);
		check(server(player -> player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(30), entity -> entity.entityTags().contains("target"))
			.getFirst().isOnFire()), "The husk is not on fire");
		command("kill @e[tag=target]");
		context.waitTicks(100);

		command("execute at @p run summon minecraft:blaze ~ ~ ~4 {NoAI:1b,Tags:[\"target\"]}");
		context.waitTicks(8);
		press(InputConstants.KEY_V);
		context.waitTicks(18);
		check(server(player -> PlayerData.cooldownLeft(player, Moves.CINDER_BURST)) > 0, "The second burst never fired");
		check(targetHealth() == 20, "Fire should not hurt a blaze");
		command("kill @e[tag=target]");

	}

	private void recipesLoad() {
		for (Move move : Moves.all()) {
			check(server(player -> player.level().getServer().getRecipeManager()
				.byKey(ResourceKey.create(Registries.RECIPE, WildArts.id(move.id() + "_scroll"))).isPresent()),
				"No recipe for " + move.id());
		}
	}

	/** Rolls the game's real loot many times, as if a player opened the chest or killed the mob. */
	private void scrollsDropAtTheRightRate(float dropRate, int looting) {
		int rolls = 4000;
		for (ScrollLoot.Source source : ScrollLoot.SOURCES) {
			String name = source.table().identifier().getPath();
			double rate = countScrolls(source, true, rolls) / (double) rolls;
			double chance = Math.min(1, (source.chance() + (source.fromMob() ? looting * 0.01 : 0)) * dropRate);
			// Five standard deviations, so a correct rate practically never fails.
			double allowed = 5 * Math.sqrt(chance * (1 - chance) / rolls);
			System.out.printf("LOOT %-36s %-14s want %.2f got %.3f%n", name, source.move().id(), chance, rate);
			check(Math.abs(rate - chance) <= allowed, name + " dropped scrolls at " + rate);
			if (source.fromMob()) {
				check(countScrolls(source, false, rolls) == 0, name + " dropped a scroll without a player kill");
			}
		}
	}

	/** None at all, twice as many, and as many as possible, with and without Looting. */
	private void dropRateChangesLoot() {
		for (float dropRate : List.of(0F, 2F, 100F)) {
			ServerSettings.useFromServer(new ServerSettings(ServerSettings.DEFAULT.scrollsPerStar(), dropRate, Map.of()));
			command("reload");
			context.waitTicks(100);
			scrollsDropAtTheRightRate(dropRate, 0);
			command("item replace entity @p weapon.mainhand with minecraft:diamond_sword[minecraft:enchantments={\"minecraft:looting\":3}]");
			context.waitTicks(5);
			scrollsDropAtTheRightRate(dropRate, 3);
			command("item replace entity @p weapon.mainhand with minecraft:air");
			context.waitTicks(5);
		}
		ServerSettings.reset();
	}

	/** No recipe, no recipe to unlock, nothing in chests or from mobs, and nothing in the creative tab. */
	private void turnedOffMovesCantBeFound() {
		ServerSettings.useFromServer(new ServerSettings(ServerSettings.DEFAULT.scrollsPerStar(), 1,
			Map.of("rime_shard", new MoveSettings(false, 1, 1))));
		checkOnlyFindable(false);
		ServerSettings.reset();
		checkOnlyFindable(true);
	}

	/** Every move can be found, except Rime Shard while it is turned off. */
	private void checkOnlyFindable(boolean rimeShard) {
		command("reload");
		context.waitTicks(100);
		for (Move move : Moves.all()) {
			boolean expected = move != Moves.RIME_SHARD || rimeShard;
			check(server(player -> player.level().getServer().getRecipeManager()
				.byKey(ResourceKey.create(Registries.RECIPE, WildArts.id(move.id() + "_scroll"))).isPresent()) == expected,
				"Wrong recipe for " + move.id());
			check(server(player -> player.level().getServer().getAdvancements()
				.get(WildArts.id("recipes/misc/" + move.id() + "_scroll")) != null) == expected, "Wrong recipe unlock for " + move.id());
			check(server(player -> {
				CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(WildArts.id("moves"));
				tab.buildContents(new CreativeModeTab.ItemDisplayParameters(player.level().enabledFeatures(), true, player.level().registryAccess()));
				return tab.contains(new ItemStack(ModContent.scroll(move)));
			}) == expected, "Wrong creative tab for " + move.id());
		}
		for (ScrollLoot.Source source : ScrollLoot.SOURCES) {
			boolean expected = source.move() != Moves.RIME_SHARD || rimeShard;
			check(countScrolls(source, true, 1000) > 0 == expected, "Wrong loot in " + source.table().identifier().getPath());
		}
	}

	private int countScrolls(ScrollLoot.Source source, boolean byPlayer, int rolls) {
		return server(player -> {
			LootParams.Builder builder = new LootParams.Builder(player.level())
				.withParameter(LootContextParams.ORIGIN, player.position())
				.withParameter(LootContextParams.THIS_ENTITY, player);
			if (source.fromMob()) {
				builder.withParameter(LootContextParams.DAMAGE_SOURCE, player.level().damageSources().generic());
				if (byPlayer) {
					builder.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player);
					builder.withParameter(LootContextParams.ATTACKING_ENTITY, player);
				}
			}
			LootParams params = builder.create(source.fromMob() ? LootContextParamSets.ENTITY : LootContextParamSets.CHEST);
			LootTable table = player.level().getServer().reloadableRegistries().getLootTable(source.table());
			int found = 0;
			for (int i = 0; i < rolls; i++) {
				for (ItemStack stack : table.getRandomItems(params)) {
					if (stack.is(ModContent.scroll(source.move()))) {
						found++;
					}
				}
			}
			return found;
		});
	}
}

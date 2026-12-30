package wildarts.test;

import com.mojang.blaze3d.platform.InputConstants;
import wildarts.WildArts;
import wildarts.ModContent;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.ScrollLoot;
import wildarts.ServerSettings;
import wildarts.ServerSettings.MoveSettings;
import wildarts.move.Move;
import wildarts.move.Moves;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;

/** Recipes, drop rates, and the fire, ice and lightning moves. */
public class LootAndElementsTest extends MoveTest {
	@Override
	protected void play() {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			prepare(world);
			recipesLoad();
			scrollsDropAtTheRightRate();
			cinderBurstBurnsButNotBlazes();
			rimeShardSlowsAGroup();
			arcBoltJumps();
			turnedOffMovesCantBeFound();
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
	private void scrollsDropAtTheRightRate() {
		int rolls = 4000;
		for (ScrollLoot.Source source : ScrollLoot.SOURCES) {
			String name = source.table().identifier().getPath();
			double rate = countScrolls(source, true, rolls) / (double) rolls;
			// Five standard deviations, so a correct rate practically never fails.
			double allowed = 5 * Math.sqrt(source.chance() * (1 - source.chance()) / rolls);
			System.out.printf("LOOT %-36s %-14s want %.2f got %.3f%n", name, source.move().id(), source.chance(), rate);
			check(Math.abs(rate - source.chance()) <= allowed, name + " dropped scrolls at " + rate);
			if (source.fromMob()) {
				check(countScrolls(source, false, rolls) == 0, name + " dropped a scroll without a player kill");
			}
		}
	}

	/** No recipe, no recipe to unlock, nothing in chests or from mobs, and nothing in the creative tab. */
	private void turnedOffMovesCantBeFound() {
		ServerSettings.useFromServer(new ServerSettings(ServerSettings.DEFAULT.scrollsPerStar(),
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

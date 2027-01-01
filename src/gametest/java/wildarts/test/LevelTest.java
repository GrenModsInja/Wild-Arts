package wildarts.test;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import wildarts.ModContent;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.ServerSettings;
import wildarts.ServerSettings.MoveSettings;
import wildarts.ServerSettings.Parsed;
import wildarts.move.Marks;
import wildarts.move.Move;
import wildarts.move.Moves;
import wildarts.move.TideStar;

/** Leveling moves up with scrolls, what each star gives, and crafting. */
public class LevelTest extends MoveTest {
	@Override
	protected void play() {
		oldSavesStillLoad();
		settingsAreChecked();
		settingsFileIsKept();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			prepare(world);
			crafting();
			scrollsLevelUp();
			damageGoesUpAtThree();
			tideThrowsFive();
			quakeReachesFarther();
			cinderFiresFive();
			rimeReachesFarther();
			arcJumpsToFour();
			vinesHoldThree();
			brushfireCountsFiveShots();
			shadowHidesAtFive();
			galeGoesFarther();
			settingsChangeMoves();
		}
	}

	private void oldSavesStillLoad() {
		PlayerMoves old = PlayerMoves.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
			"{\"learned\":[\"arc_bolt\"],\"slots\":[\"arc_bolt\",\"\",\"\",\"\"]}")).getOrThrow();
		check(old.level("arc_bolt") == 1 && old.level("gale_dash") == 0, "A save from before stars loads wrongly: " + old);
		PlayerMoves extra = old.addScroll("arc_bolt").addScroll("arc_bolt");
		PlayerMoves loaded = PlayerMoves.CODEC.encodeStart(JsonOps.INSTANCE, extra)
			.flatMap(json -> PlayerMoves.CODEC.parse(JsonOps.INSTANCE, json)).getOrThrow();
		check(loaded.equals(extra), "Stars are lost when saving");
	}

	private void settingsAreChecked() {
		check(ServerSettings.current().scrollsPerStar().equals(List.of(2, 4, 8, 16)), "Wrong normal costs: " + ServerSettings.current());
		Parsed good = ServerSettings.parse(
			"{\"scrollsPerStar\": [1, 2, 3, 4], \"scrollDropRate\": 2.5, \"moves\": {\"arc_bolt\": {\"damage\": 0.5, \"cooldown\": 2}, \"gale_dash\": {\"enabled\": false, \"damage\": 3}}}");
		check(good.problems().isEmpty(), "Good settings had problems: " + good.problems());
		check(good.settings().equals(new ServerSettings(List.of(1, 2, 3, 4), 2.5F,
			Map.of("arc_bolt", new MoveSettings(true, 0.5F, 2), "gale_dash", new MoveSettings(false, 3, 1)))), "Good settings were read as " + good.settings());
		ByteBuf sent = Unpooled.buffer();
		ServerSettings.CODEC.encode(sent, good.settings());
		check(ServerSettings.CODEC.decode(sent).equals(good.settings()), "Settings change on the way to a player");
		Parsed none = ServerSettings.parse("{\"scrollDropRate\": 0}");
		check(none.problems().isEmpty() && none.settings().scrollDropRate() == 0, "Scroll drops can't be turned off: " + none);
		Parsed old = ServerSettings.parse("{\"scrollsPerStar\": [1, 1, 1, 1]}");
		check(old.problems().isEmpty() && old.settings().scrollsPerStar().equals(List.of(1, 1, 1, 1))
			&& old.settings().scrollDropRate() == 1, "A beta 2 file was read as " + old);

		for (String bad : List.of("", "{ oops", "[]", "{\"scrollsPerStar\": [1, 2]}", "{\"scrollsPerStar\": [0, 1, 2, 3]}",
			"{\"scrollsPerStar\": null}", "{\"scrollsPerStar\": [\"many\", 1, 2, 3]}", "{\"scrollsPerStar\": [1, 2, 3, null]}",
			"{\"scrollsPerStar\": [1, 2, 3, 4.5]}", "{\"moves\": 3}", "{\"moves\": {\"arc_bolt\": 2}}", "{\"moves\": {\"arc_blot\": {}}}",
			"{\"moves\": {\"arc_bolt\": {\"damage\": 0}}}", "{\"moves\": {\"arc_bolt\": {\"damage\": -1}}}",
			"{\"moves\": {\"arc_bolt\": {\"cooldown\": \"2\"}}}", "{\"moves\": {\"arc_bolt\": {\"cooldown\": 1000}}}",
			"{\"moves\": {\"arc_bolt\": {\"enabled\": \"false\"}}}", "{\"moves\": {\"arc_bolt\": {\"enabled\": 0}}}",
			"{\"scrollDropRate\": -1}", "{\"scrollDropRate\": 101}", "{\"scrollDropRate\": \"2\"}", "{\"scrollDropRate\": null}",
			"{\"moves\": {\"arc_bolt\": {\"damge\": 2}}}")) {
			Parsed parsed = ServerSettings.parse(bad);
			check(parsed.problems().size() == 1, "Broken settings gave " + parsed.problems() + ": " + bad);
			check(parsed.settings().scrollsPerStar().equals(ServerSettings.DEFAULT.scrollsPerStar())
				&& parsed.settings().scrollDropRate() == 1 && parsed.settings().moves().values().stream().allMatch(MoveSettings.DEFAULT::equals), "Broken settings were used: " + bad);
		}
		Parsed half = ServerSettings.parse("{\"scrollsPerStar\": [1], \"moves\": {\"arc_bolt\": {\"damage\": 2, \"cooldown\": -1}}}");
		check(half.settings().moves().get("arc_bolt").equals(new MoveSettings(true, 2, 1)), "One mistake undid the other settings: " + half);
	}

	/** An older file gets the new settings, a complete one keeps its layout, and a broken one is left for its owner to fix. */
	private void settingsFileIsKept() {
		String added = settingsFileAfterLoading("{\"scrollsPerStar\": [1, 2, 3, 4]}");
		Parsed parsed = ServerSettings.parse(added);
		check(parsed.problems().isEmpty() && parsed.settings().scrollsPerStar().equals(List.of(1, 2, 3, 4)) && added.contains("\"scrollDropRate\": 1.0")
			&& parsed.settings().moves().size() == Moves.all().size(), "An older file became " + added);
		String complete = added.replaceAll("\\s+", " ").replaceFirst("1\\.0", "0.3");
		check(settingsFileAfterLoading(complete).equals(complete), "A complete file was changed");
		String broken = "{\"scrollsPerStar\": [1, 2]}";
		check(settingsFileAfterLoading(broken).equals(broken), "A file with a mistake was changed");
		settingsFileAfterLoading("{}");
		check(ServerSettings.current().scrollsPerStar().equals(ServerSettings.DEFAULT.scrollsPerStar()), "The normal settings did not come back");
	}

	private String settingsFileAfterLoading(String text) {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("wildarts.json");
		return context.computeOnClient(minecraft -> {
			try {
				Files.writeString(path, text);
				ServerSettings.load();
				return Files.readString(path);
			} catch (IOException problem) {
				throw new AssertionError(problem);
			}
		});
	}

	/** Half the damage and twice the cooldown, in a fight and in the menu. */
	private void settingsChangeMoves() {
		for (Move move : List.of(Moves.QUAKE_STOMP, Moves.RIME_SHARD, Moves.ARC_BOLT)) {
			ServerSettings.reset();
			float normal = damageAt(move, 1);
			int normalCooldown = move.cooldownTicks(1);
			ServerSettings.useFromServer(new ServerSettings(List.of(2, 4, 8, 16), 1, Map.of(move.id(), new MoveSettings(true, 0.5F, 2))));
			float changed = damageAt(move, 1);
			check(Math.abs(changed - normal / 2) < 0.1F, move.id() + " did " + changed + " instead of half of " + normal);
			check(move.cooldownTicks(1) == normalCooldown * 2, move.id() + " has a cooldown of " + move.cooldownTicks(1));
			equip(move, 1);
			press(InputConstants.KEY_V);
			context.waitTicks(3);
			int left = server(player -> PlayerData.cooldownLeft(player, move));
			check(left > normalCooldown, move.id() + " used its normal cooldown: " + left);
		}
		press(InputConstants.KEY_K);
		context.waitTicks(10);
		// The first card, to see its numbers.
		context.getInput().setCursorPos(107, 150);
		context.waitTicks(5);
		context.takeScreenshot("settings_in_menu");
		press(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		ServerSettings.useFromServer(new ServerSettings(List.of(2, 4, 8, 16), 1, Map.of("arc_bolt", new MoveSettings(true, -1, 1))));
		check(ServerSettings.move("arc_bolt").damage() == 0.5F, "Impossible settings from a server were used");
		ServerSettings.useFromServer(new ServerSettings(List.of(2, 4, 8, 16), -1, Map.of()));
		check(ServerSettings.current().scrollDropRate() == 1, "An impossible drop rate from a server was used");
		ServerSettings.reset();
		wildfireUsesTheDashSetting();
	}

	/** Gale Dash only hurts burning targets, normally for 4. */
	private void wildfireUsesTheDashSetting() {
		ServerSettings.useFromServer(new ServerSettings(List.of(2, 4, 8, 16), 1, Map.of("gale_dash", new MoveSettings(true, 5, 1))));
		equip(Moves.GALE_DASH, 1);
		summon("iron_golem", "~", "~4");
		server(player -> {
			player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.blockPosition()).inflate(30),
				entity -> entity.entityTags().contains("target")).forEach(target -> target.igniteForSeconds(10));
			return null;
		});
		press(InputConstants.KEY_V);
		context.waitTicks(5);
		float lost = 100 - targetHealth();
		check(lost >= 20 && lost <= 22, "Wildfire did " + lost + " instead of 20");
		clear();
		ServerSettings.reset();
	}

	private void crafting() {
		check(craft("paper", "nautilus_shell", "prismarine_crystals", "prismarine_crystals", "lapis_block").is(ModContent.scroll(Moves.TIDE_SHURIKEN)), "Tide recipe");
		check(craft("paper", "breeze_rod", "phantom_membrane", "phantom_membrane").is(ModContent.scroll(Moves.GALE_DASH)), "Gale recipe");
		check(craft("paper", "diamond", "tnt", "tnt", "iron_block").is(ModContent.scroll(Moves.QUAKE_STOMP)), "Quake recipe");
		check(craft("paper", "blaze_rod", "blaze_rod", "ghast_tear").is(ModContent.scroll(Moves.CINDER_BURST)), "Cinder recipe");
		check(craft("paper", "diamond", "blue_ice", "blue_ice").is(ModContent.scroll(Moves.RIME_SHARD)), "Rime recipe");
		check(craft("paper", "echo_shard", "lightning_rod", "lightning_rod").is(ModContent.scroll(Moves.ARC_BOLT)), "Arc recipe");
		check(craft("paper", "spore_blossom", "slime_ball", "slime_ball", "vine").is(ModContent.scroll(Moves.VINE_SNARE)), "Vine recipe");
		check(craft("paper", "crying_obsidian", "ender_pearl", "ender_pearl", "phantom_membrane").is(ModContent.scroll(Moves.SHADOW_STEP)), "Shadow recipe");
		check(craft("paper", "feather", "feather", "sugar", "sugar").isEmpty(), "The old, easy recipe still works");
	}

	private ItemStack craft(String... names) {
		return server(player -> {
			List<ItemStack> grid = new ArrayList<>();
			for (String name : names) {
				var item = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name));
				check(!new ItemStack(item).isEmpty(), "No item called " + name);
				grid.add(new ItemStack(item));
			}
			while (grid.size() < 9) {
				grid.add(ItemStack.EMPTY);
			}
			CraftingInput input = CraftingInput.of(3, 3, grid);
			return player.level().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, player.level())
				.map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
		});
	}

	/** 31 scrolls in all, one at a time with real clicks. The next one is not used up. */
	private void scrollsLevelUp() {
		List<String> heard = new CopyOnWriteArrayList<>();
		SoundEventListener listener = (sound, event, range, subtitles) -> heard.add(sound.getIdentifier().toString());
		context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
		for (int used = 1; used <= 32; used++) {
			// Refill now and then, because scrolls only stack to 16.
			if (used % 16 == 1) {
				server(player -> {
					player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.scroll(Moves.RIME_SHARD), 16));
					return null;
				});
				context.waitTicks(5);
			}
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(6);
			int level = client().level("rime_shard");
			int expected = used >= 31 ? 5 : used >= 15 ? 4 : used >= 7 ? 3 : used >= 3 ? 2 : 1;
			check(level == expected, "After " + used + " scrolls the move has " + level + " stars");
			if (used == 4) {
				check(client().progress("rime_shard") == 1, "Wrong progress: " + client().progress("rime_shard"));
				press(InputConstants.KEY_E);
				context.waitTicks(5);
				pointAtHotbar();
				context.takeScreenshot("scroll_tooltip");
				press(InputConstants.KEY_ESCAPE);
				context.waitTicks(3);
			}
		}
		check(server(player -> player.getMainHandItem().getCount()) == 1, "A mastered move should not use up scrolls");
		context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
		for (String layer : List.of("wildarts:move.scroll_open_1", "wildarts:move.scroll_open_2")) {
			check(Collections.frequency(heard, layer) == 31, "31 scrolls played " + layer + " this often: " + Collections.frequency(heard, layer));
		}
		check(Collections.frequency(heard, "minecraft:entity.player.levelup") == 5, "Only learning and new stars should cheer: " + heard);
		check(!heard.contains("minecraft:entity.experience_orb.pickup"), "Scrolls still play the experience sound");
		context.takeScreenshot("mastered");
		server(player -> {
			player.getInventory().clearContent();
			return null;
		});
	}

	private void pointAtHotbar() {
		double[] spot = context.computeOnClient(minecraft -> {
			double scale = minecraft.getWindow().getGuiScale();
			// The first hotbar slot of the 176 by 166 inventory.
			return new double[] {(minecraft.getWindow().getGuiScaledWidth() / 2.0 - 88 + 16) * scale,
				(minecraft.getWindow().getGuiScaledHeight() / 2.0 - 83 + 150) * scale};
		});
		context.getInput().setCursorPos(spot[0], spot[1]);
		context.waitTicks(5);
	}

	private void damageGoesUpAtThree() {
		for (Move move : List.of(Moves.TIDE_SHURIKEN, Moves.CINDER_BURST, Moves.RIME_SHARD, Moves.ARC_BOLT, Moves.QUAKE_STOMP)) {
			float weak = damageAt(move, 1);
			float strong = damageAt(move, 3);
			System.out.println("LEVEL " + move.id() + " did " + weak + " at one star and " + strong + " at three");
			check(strong > weak + 0.4F, move.id() + " is not stronger at three stars");
			check(strong < weak * 1.4F, move.id() + " got too strong: " + weak + " to " + strong);
		}
	}

	/** Damage to an iron golem, which has no armor and plenty of health. */
	private float damageAt(Move move, int level) {
		equip(move, level);
		summon("iron_golem", "~", "~3");
		press(InputConstants.KEY_V);
		context.waitTicks(18);
		float lost = 100 - targetHealth();
		int cooldown = server(player -> PlayerData.cooldownLeft(player, move));
		check(cooldown > 0 && cooldown <= move.cooldownTicks(level), "Wrong cooldown for " + move.id() + ": " + cooldown);
		clear();
		return lost;
	}

	private void tideThrowsFive() {
		equip(Moves.TIDE_SHURIKEN, 5);
		press(InputConstants.KEY_V);
		context.waitTicks(2);
		int stars = server(player -> player.level().getEntitiesOfClass(TideStar.class,
			new AABB(player.blockPosition()).inflate(40)).size());
		check(stars == 5, "Tide Shuriken threw " + stars + " stars");
		context.takeScreenshot("five_stars");
		context.waitTicks(60);
	}

	private void quakeReachesFarther() {
		for (int level : new int[] {1, 5}) {
			equip(Moves.QUAKE_STOMP, level);
			summon("husk", "~", "~5.8");
			press(InputConstants.KEY_V);
			context.waitTicks(5);
			check(count(husk -> husk.getHealth() < 20) == (level == 5 ? 1 : 0), "Wrong Quake Stomp reach at " + level);
			clear();
		}
	}

	private void cinderFiresFive() {
		equip(Moves.CINDER_BURST, 5);
		summon("iron_golem", "~", "~3");
		press(InputConstants.KEY_V);
		context.waitTicks(26);
		float lost = 100 - targetHealth();
		check(lost >= 12.5F && lost <= 15.5F, "Five shots did " + lost);
		clear();
	}

	private void rimeReachesFarther() {
		for (int level : new int[] {1, 5}) {
			equip(Moves.RIME_SHARD, level);
			summon("husk", "~", "~6");
			summon("husk", "~3.3", "~6");
			press(InputConstants.KEY_V);
			context.waitTicks(10);
			check(count(husk -> husk.hasEffect(MobEffects.SLOWNESS)) == (level == 5 ? 2 : 1), "Wrong Rime Shard reach at " + level);
			check(count(husk -> husk.hasEffect(MobEffects.SLOWNESS) && husk.getEffect(MobEffects.SLOWNESS).getDuration() > 80)
				== (level == 5 ? 2 : 0), "Wrong slowing time at " + level);
			clear();
		}
	}

	private void arcJumpsToFour() {
		for (int level : new int[] {1, 5}) {
			equip(Moves.ARC_BOLT, level);
			for (String x : List.of("~", "~1.5", "~-1.5", "~3", "~-3")) {
				summon("husk", x, "~6");
			}
			press(InputConstants.KEY_V);
			context.waitTicks(5);
			check(count(husk -> husk.getHealth() < 20) == (level == 5 ? 5 : 3), "Wrong number of jumps at " + level);
			clear();
		}
	}

	private void vinesHoldThree() {
		for (int level : new int[] {1, 5}) {
			equip(Moves.VINE_SNARE, level);
			for (String x : List.of("~", "~1.5", "~-1.5", "~3")) {
				summon("husk", x, "~6");
			}
			press(InputConstants.KEY_V);
			context.waitTicks(5);
			check(count(Marks::isSnared) == (level == 5 ? 3 : 1), "Wrong number of snared husks at " + level + ": " + count(Marks::isSnared));
			clear();
		}
	}

	private void brushfireCountsFiveShots() {
		equip(Moves.VINE_SNARE, 1);
		summon("ravager", "~", "~4");
		press(InputConstants.KEY_V);
		context.waitTicks(4);
		equip(Moves.CINDER_BURST, 5);
		float before = targetHealth();
		press(InputConstants.KEY_V);
		context.waitTicks(28);
		float lost = before - targetHealth();
		// Up to two points are from the flames.
		check(lost >= 18.75F && lost <= 20.75F, "Five shots of Brushfire did " + lost);
		clear();
	}

	private void shadowHidesAtFive() {
		Vec3 start = server(player -> player.position());
		for (int level : new int[] {1, 3, 5}) {
			equip(Moves.SHADOW_STEP, level);
			summon("iron_golem", "~", "~5");
			press(InputConstants.KEY_V);
			context.waitTicks(5);
			check(100 - targetHealth() == (level == 1 ? 5 : 6), "Shadow Step did " + (100 - targetHealth()) + " at " + level);
			check(server(player -> player.hasEffect(MobEffects.INVISIBILITY)) == (level == 5), "Wrong hiding at " + level);
			context.waitTicks(60);
			check(server(player -> !player.hasEffect(MobEffects.INVISIBILITY)), "The player stayed hidden");
			server(player -> player.teleportTo(player.level(), start.x, start.y, start.z, java.util.Set.of(), 0, 0, true));
			clear();
		}
	}

	private void galeGoesFarther() {
		double last = 0;
		for (int level : new int[] {1, 3, 5}) {
			equip(Moves.GALE_DASH, level);
			command("tp @p ~ ~ ~ 0 0");
			context.waitTicks(3);
			double before = server(player -> player.getZ());
			press(InputConstants.KEY_V);
			context.waitTicks(25);
			double moved = server(player -> player.getZ()) - before;
			System.out.println("LEVEL gale_dash went " + moved + " at " + level);
			check(moved > last + 0.7, "Gale Dash did not go farther at " + level + ": " + moved);
			last = moved;
			command("tp @p ~ ~ ~-" + moved);
			context.waitTicks(5);
		}
	}

	private void equip(Move move, int level) {
		server(player -> {
			PlayerMoves moves = PlayerMoves.NONE.learn(move.id());
			while (moves.level(move.id()) < level) {
				moves = moves.addScroll(move.id());
			}
			player.setAttached(PlayerData.MOVES, moves);
			player.removeAttached(PlayerData.COOLDOWNS);
			return null;
		});
		context.waitTicks(5);
	}

	private void summon(String mob, String x, String z) {
		command("execute at @p run summon minecraft:" + mob + " " + x + " ~ " + z + " {NoAI:1b,OnGround:1b,Tags:[\"target\"]}");
		context.waitTicks(4);
	}

	private void clear() {
		command("kill @e[tag=target]");
		context.waitTicks(25);
	}

	private long count(Predicate<LivingEntity> test) {
		return server(player -> player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(30), entity -> entity.entityTags().contains("target"))
			.stream().filter(test).count());
	}
}

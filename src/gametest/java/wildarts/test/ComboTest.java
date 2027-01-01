package wildarts.test;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import wildarts.ModContent;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.client.GuideScreen;
import wildarts.client.MoveScreen;
import wildarts.client.WildArtsClient;
import wildarts.move.Combo;
import wildarts.move.Marks;
import wildarts.move.Matchup;
import wildarts.move.Move;
import wildarts.move.Moves;

/** Element matchups and combos, and the hints that teach them. Ravagers have 100 health, no armor and no matchup here. */
public class ComboTest extends MoveTest {
	@Override
	protected void play() {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			prepare(world);
			command("weather clear");
			learningExplainsCombos();
			matchups();
			surge();
			rainCountsAsWet();
			deepFreeze();
			shatter();
			wildfire();
			overgrowth();
			brushfire();
			luckyEffects();
			guide();
		}
	}

	private void learningExplainsCombos() {
		for (Move move : List.of(Moves.TIDE_SHURIKEN, Moves.ARC_BOLT)) {
			server(player -> {
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.scroll(move)));
				return null;
			});
			context.waitTicks(5);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(8);
		}
		context.takeScreenshot("new_combo");
	}

	private void matchups() {
		matchup(Moves.TIDE_SHURIKEN, "blaze", Matchup.STRONG);
		matchup(Moves.TIDE_SHURIKEN, "drowned", Matchup.RESISTED);
		matchup(Moves.CINDER_BURST, "stray", Matchup.STRONG);
		matchup(Moves.CINDER_BURST, "guardian", Matchup.RESISTED);
		matchup(Moves.CINDER_BURST, "blaze", Matchup.NO_EFFECT);
		matchup(Moves.RIME_SHARD, "magma_cube", Matchup.STRONG);
		matchup(Moves.RIME_SHARD, "stray", Matchup.RESISTED);
		matchup(Moves.ARC_BOLT, "drowned", Matchup.STRONG);
		matchup(Moves.ARC_BOLT, "creeper", Matchup.RESISTED);
		matchup(Moves.QUAKE_STOMP, "skeleton", Matchup.STRONG);
		matchup(Moves.QUAKE_STOMP, "slime", Matchup.RESISTED);
		matchup(Moves.VINE_SNARE, "ravager", Matchup.STRONG);
		matchup(Moves.VINE_SNARE, "bogged", Matchup.RESISTED);
		matchup(Moves.SHADOW_STEP, "witch", Matchup.STRONG);
		matchup(Moves.SHADOW_STEP, "enderman", Matchup.RESISTED);
		matchup(Moves.GALE_DASH, "blaze", Matchup.NORMAL);

		equip(Moves.ARC_BOLT);
		summon("iron_golem", "~", "~4");
		context.takeScreenshot("aim_strong");
		use();
		context.waitTicks(3);
		context.takeScreenshot("hit_strong");
		near(100 - targetHealth(), 9, "Arc Bolt on a golem");
		clear();

		equip(Moves.RIME_SHARD);
		summon("polar_bear", "~", "~4");
		// A level throw only skims the top of a polar bear, and sometimes misses it.
		command("tp @p ~ ~ ~ 0 10");
		context.waitTicks(2);
		context.takeScreenshot("aim_weak");
		float before = targetHealth();
		use();
		context.waitTicks(8);
		near(before - targetHealth(), 2.5F, "Rime Shard on a polar bear");
		command("tp @p ~ ~ ~ 0 0");
		clear();
	}

	/** The server and the player's game have to agree, or the hints would be wrong. */
	private void matchup(Move move, String mob, Matchup expected) {
		summon(mob, "~", "~4");
		Matchup server = target(entity -> Matchup.of(move, entity));
		Matchup client = context.computeOnClient(minecraft -> minecraft.level.getEntitiesOfClass(LivingEntity.class,
			minecraft.player.getBoundingBox().inflate(12), entity -> entity != minecraft.player).stream()
			.map(entity -> Matchup.of(move, entity)).findFirst().orElse(null));
		check(server == expected && client == expected, move.id() + " on " + mob + " is " + server + " and " + client);
		clear();
	}

	private void surge() {
		equip(Moves.TIDE_SHURIKEN, Moves.ARC_BOLT);
		summon("ravager", "~", "~4");
		use();
		context.waitTicks(8);
		context.takeScreenshot("aim_combo");
		next();
		use();
		context.waitTicks(4);
		context.takeScreenshot("hit_combo");
		near(100 - targetHealth(), 9 + 9, "Tide Shuriken, then Arc Bolt");
		clear();

		equip(Moves.ARC_BOLT);
		summon("ravager", "~", "~4");
		use();
		context.waitTicks(4);
		near(100 - targetHealth(), 6, "Arc Bolt on a dry target");
		clear();
	}

	private void rainCountsAsWet() {
		command("weather rain");
		context.waitTicks(130);
		equip(Moves.ARC_BOLT);
		summon("ravager", "~", "~4");
		use();
		context.waitTicks(4);
		near(100 - targetHealth(), 9, "Arc Bolt in the rain");
		clear();

		// Vines can't reach a wet mob high in the air, so the hint must not promise a combo.
		summon("ravager", "~", "~4");
		check(ready(Moves.VINE_SNARE) == Combo.OVERGROWTH, "No Overgrowth in the rain");
		clear();
		command("execute at @p run summon minecraft:ravager ~ ~5 ~4 {NoAI:1b,NoGravity:1b,Tags:[\"target\"]}");
		context.waitTicks(6);
		check(ready(Moves.VINE_SNARE) == null, "Overgrowth on a mob in the air");
		clear();
		command("weather clear");
		context.waitTicks(130);
	}

	private void deepFreeze() {
		equip(Moves.RIME_SHARD);
		summon("ravager", "~", "~4");
		use();
		context.waitTicks(8);
		check(slowness() == 2, "A dry target should only be slowed, but has level " + slowness());
		clear();

		equip(Moves.TIDE_SHURIKEN, Moves.RIME_SHARD);
		summon("ravager", "~", "~4");
		use();
		context.waitTicks(8);
		next();
		use();
		context.waitTicks(8);
		context.takeScreenshot("freeze");
		check(slowness() == 9, "A soaked target should freeze, but has level " + slowness());
		check(target(entity -> entity.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0), "A frozen target can still walk");
		context.waitTicks(40);
		check(slowness() == 2, "Freezing should wear off into slowness, but has level " + slowness());
		clear();
	}

	private void shatter() {
		equip(Moves.RIME_SHARD, Moves.QUAKE_STOMP);
		// Ravagers shrug off half of Quake Stomp, so this uses a mob without a matchup.
		summon("warden", "~", "~3");
		float before = targetHealth();
		use();
		context.waitTicks(8);
		next();
		use();
		context.waitTicks(4);
		context.takeScreenshot("shatter");
		near(before - targetHealth(), 5 + 9, "Rime Shard, then Quake Stomp");
		clear();
	}

	private void wildfire() {
		equip(Moves.CINDER_BURST, Moves.GALE_DASH);
		summon("ravager", "~", "~3");
		command("execute at @p run summon minecraft:cow ~2.5 ~ ~4 {NoAI:1b,OnGround:1b,Tags:[\"bystander\"]}");
		use();
		context.waitTicks(18);
		check(target(LivingEntity::isOnFire), "Cinder Burst did not start a fire");
		check(!burning("bystander"), "The bystander should not burn yet");
		float before = targetHealth();
		next();
		use();
		context.waitTicks(3);
		context.takeScreenshot("wildfire");
		float lost = before - targetHealth();
		check(lost >= 4 && lost <= 5, "Wildfire did " + lost);
		check(burning("bystander"), "The fire did not spread");
		check(server(player -> !player.isOnFire()), "Wildfire burned its own player");
		command("kill @e[tag=bystander]");
		clear();
		command("tp @p ~ ~ ~ 0 0");
	}

	/** Vines hold a dry mob for 3 seconds and a soaked one for 5, for the same damage. */
	private void overgrowth() {
		equip(Moves.VINE_SNARE);
		summon("warden", "~", "~4");
		float before = targetHealth();
		use();
		context.waitTicks(4);
		near(before - targetHealth(), 3, "Vine Snare on a dry target");
		check(target(Marks::isSnared), "Vine Snare did not hold a dry target");
		context.waitTicks(62);
		check(!target(Marks::isSnared) && slowness() == -1, "A dry target was held too long");
		clear();

		equip(Moves.TIDE_SHURIKEN, Moves.VINE_SNARE);
		summon("warden", "~", "~4");
		before = targetHealth();
		use();
		context.waitTicks(8);
		next();
		check(ready(Moves.VINE_SNARE) == Combo.OVERGROWTH, "No Overgrowth on a soaked target");
		use();
		context.waitTicks(4);
		context.takeScreenshot("overgrowth");
		near(before - targetHealth(), 9 + 3, "Tide Shuriken, then Vine Snare");
		context.waitTicks(86);
		check(target(Marks::isSnared) && slowness() == 9, "A soaked target got out early");
		context.waitTicks(16);
		check(!target(Marks::isSnared) && slowness() == -1, "A soaked target was held too long");
		clear();
	}

	/** Fire hurts a snared mob more, and frees it early. That also works on vines that Tide Shuriken made stronger. */
	private void brushfire() {
		for (boolean soaked : new boolean[] {false, true}) {
			equip(Moves.VINE_SNARE, Moves.CINDER_BURST, Moves.TIDE_SHURIKEN);
			summon("ravager", "~", "~4");
			check(ready(Moves.CINDER_BURST) == null, "Brushfire without vines");
			if (soaked) {
				context.runOnClient(minecraft -> WildArtsClient.selectedSlot = 2);
				use();
				context.waitTicks(8);
				context.runOnClient(minecraft -> WildArtsClient.selectedSlot = 0);
			}
			use();
			context.waitTicks(4);
			next();
			check(ready(Moves.CINDER_BURST) == Combo.BRUSHFIRE, "No Brushfire on a snared target");
			float before = targetHealth();
			use();
			context.waitTicks(17);
			context.takeScreenshot(soaked ? "brushfire_soaked" : "brushfire");
			float lost = before - targetHealth();
			System.out.println("COMBO Brushfire did " + lost);
			// Three shots, and up to one point from the flames.
			check(lost >= 9 && lost <= 10, "Brushfire did " + lost);
			check(target(Marks::isSnared), "The vines burned away too soon");
			context.waitTicks(20);
			check(!target(Marks::isSnared) && slowness() == -1, "The vines did not burn away");
			clear();
		}

		equip(Moves.VINE_SNARE, Moves.CINDER_BURST);
		summon("warden", "~", "~4");
		use();
		context.waitTicks(4);
		check(target(Marks::isSnared) && ready(Moves.CINDER_BURST) == null, "Brushfire on a fireproof target");
		clear();
	}

	/** The combo this move would finish. The server and the player's game have to agree, or the hints would be wrong. */
	private Combo ready(Move move) {
		Combo server = target(entity -> Combo.ready(move, entity));
		Combo client = context.computeOnClient(minecraft -> minecraft.level.getEntitiesOfClass(LivingEntity.class,
			minecraft.player.getBoundingBox().inflate(12), entity -> entity != minecraft.player).stream()
			.map(entity -> Combo.ready(move, entity)).filter(Objects::nonNull).findFirst().orElse(null));
		check(server == client, "The server says " + server + " and the player's game says " + client);
		return server;
	}

	private void luckyEffects() {
		for (Move move : Moves.all()) {
			int lucky = server(player -> {
				int count = 0;
				for (int roll = 0; roll < 20000; roll++) {
					count += move.isLucky(player.level()) ? 1 : 0;
				}
				return count;
			});
			check(Math.abs(lucky / 200F - move.chance()) < 2, move.id() + " was lucky " + lucky + " times out of 20000");
		}
		for (int chance : new int[] {0, 100}) {
			System.setProperty("wildarts.testChance", "" + chance);
			boolean lucky = chance == 100;
			equip(Moves.ARC_BOLT);
			summon("ravager", "~", "~4");
			use();
			context.waitTicks(4);
			context.takeScreenshot("paralyzed_" + chance);
			check(slowness() == (lucky ? 5 : -1), "Arc Bolt at " + chance + "% gave slowness " + slowness());
			context.waitTicks(20);
			check(slowness() == -1, "Paralysis did not wear off");
			clear();

			equip(Moves.QUAKE_STOMP);
			summon("ravager", "~", "~3");
			use();
			context.waitTicks(4);
			context.takeScreenshot("dazed_" + chance);
			check(target(entity -> entity.hasEffect(MobEffects.WEAKNESS)) == lucky, "Quake Stomp at " + chance + "% dazed wrongly");
			check(server(player -> !player.hasEffect(MobEffects.WEAKNESS) && !player.hasEffect(MobEffects.SLOWNESS)),
				"A lucky effect hit its own player");
			clear();

			equip(Moves.RIME_SHARD);
			summon("ravager", "~", "~4");
			use();
			context.waitTicks(8);
			check(slowness() == 2, "Rime Shard should always slow mobs");
			clear();
		}
		System.clearProperty("wildarts.testChance");
	}

	private void guide() {
		equip(Moves.TIDE_SHURIKEN, Moves.ARC_BOLT, Moves.RIME_SHARD, Moves.QUAKE_STOMP);
		context.waitTicks(100);
		for (int[] size : new int[][] {{854, 480}, {640, 480}}) {
			context.getInput().resizeWindow(size[0], size[1]);
			context.waitTicks(5);
			press(InputConstants.KEY_K);
			context.waitForScreen(MoveScreen.class);
			context.waitTicks(15);
			context.getInput().setCursorPos(size[0] * 0.14, size[1] * 0.32);
			context.waitTicks(8);
			context.takeScreenshot("partners_" + size[0]);
			context.clickScreenButton("screen.wildarts.guide");
			context.waitForScreen(GuideScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("combos_" + size[0]);
			context.clickScreenButton("screen.wildarts.matchups");
			context.waitTicks(5);
			context.takeScreenshot("matchups_" + size[0]);
			context.clickScreenButton("gui.back");
			context.waitForScreen(MoveScreen.class);
			press(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
		}
	}

	private void use() {
		press(InputConstants.KEY_V);
	}

	private void next() {
		press(InputConstants.KEY_Z);
		context.waitTicks(2);
	}

	/** Puts moves in the slots in this order, and selects the first. */
	private void equip(Move... moves) {
		server(player -> {
			PlayerMoves all = PlayerMoves.NONE;
			for (Move move : moves) {
				all = all.learn(move.id());
			}
			player.setAttached(PlayerData.MOVES, all);
			player.removeAttached(PlayerData.COOLDOWNS);
			return null;
		});
		context.runOnClient(minecraft -> WildArtsClient.selectedSlot = 0);
		context.waitTicks(5);
	}

	private void summon(String mob, String x, String z) {
		command("execute at @p run summon minecraft:" + mob + " " + x + " ~ " + z + " {NoAI:1b,OnGround:1b,Tags:[\"target\"]}");
		context.waitTicks(6);
	}

	/** Removes the mob without a death animation, so the next one is never confused with it. */
	private void clear() {
		server(player -> {
			player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.blockPosition()).inflate(40),
				entity -> entity.entityTags().contains("target")).forEach(LivingEntity::discard);
			return null;
		});
		context.waitTicks(5);
	}

	private <T> T target(Function<LivingEntity, T> question) {
		return server(player -> question.apply(player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(30), entity -> entity.entityTags().contains("target")).getFirst()));
	}

	private boolean burning(String tag) {
		return server(player -> player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(30), entity -> entity.entityTags().contains(tag)).getFirst().isOnFire());
	}

	private int slowness() {
		MobEffectInstance effect = target(entity -> entity.getEffect(MobEffects.SLOWNESS));
		return effect == null ? -1 : effect.getAmplifier();
	}

	private static void near(float actual, float expected, String what) {
		System.out.println("COMBO " + what + " did " + actual);
		check(Math.abs(actual - expected) < 0.3F, what + " did " + actual + " instead of " + expected);
	}
}

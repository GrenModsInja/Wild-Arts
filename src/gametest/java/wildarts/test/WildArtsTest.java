package wildarts.test;

import com.mojang.blaze3d.platform.InputConstants;
import wildarts.ModContent;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.client.WildArtsClient;
import wildarts.client.MoveScreen;
import wildarts.move.Move;
import wildarts.move.Moves;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Learning, the first three moves, swapping, the menu and saving. */
public class WildArtsTest extends MoveTest {
	@Override
	protected void play() {
		PlayerMoves saved;
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			prepare(world);

			scrollsTeachMoves();
			shurikenHitsWithEveryStar();
			cooldownBlocksReuse();
			swapAndDash();
			quakeHitsNearbyMobs();
			startFight();
			menuEquipsAndLocksInCombat();
			movesSurviveDeath();
			saved = server(PlayerData::moves);
		}
		try (TestSingleplayerContext world = save.open()) {
			this.world = world;
			context.waitTicks(40);
			check(server(PlayerData::moves).equals(saved), "Rejoining lost the moves");
			check(client().equals(saved), "The client lost the moves after rejoining");
		}
	}

	private void scrollsTeachMoves() {
		for (Move move : Moves.all()) {
			server(player -> {
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.scroll(move), 2));
				return null;
			});
			context.waitTicks(5);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(8);
			check(server(player -> PlayerData.moves(player).knows(move.id())), "Did not learn " + move.id());
			check(server(player -> player.getMainHandItem().getCount()) == 1, "Learning should use one scroll");
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitTicks(8);
			check(server(player -> player.getMainHandItem().isEmpty()), "A second scroll should be used too");
			check(client().progress(move.id()) == 1, "The second scroll should count toward the next star");
		}
		context.takeScreenshot("hud_and_scroll");
		server(player -> {
			player.getInventory().clearContent();
			return null;
		});
		check(client().slots().equals(List.of("tide_shuriken", "gale_dash", "quake_stomp", "cinder_burst")),
			"The client has the wrong slots: " + client().slots());
	}

	private void shurikenHitsWithEveryStar() {
		command("execute at @p run summon minecraft:husk ~ ~ ~2 {NoAI:1b,Tags:[\"target\"]}");
		context.waitTicks(10);
		press(InputConstants.KEY_V);
		context.waitTicks(1);
		context.takeScreenshot("tide_shuriken");
		context.waitTicks(10);
		// 9 damage, less a husk's 2 armor points.
		float lost = 20 - targetHealth();
		check(lost > 6.5F && lost <= 9, "Expected all three stars to hit, but the damage was " + lost);
	}

	private void cooldownBlocksReuse() {
		float before = targetHealth();
		press(InputConstants.KEY_V);
		context.waitTicks(10);
		check(targetHealth() == before, "The move worked during its cooldown");
		command("kill @e[tag=target]");
		context.waitTicks(60);
		check(server(player -> PlayerData.cooldownLeft(player, Moves.TIDE_SHURIKEN)) == 0, "The cooldown never ended");
	}

	private void swapAndDash() {
		press(InputConstants.KEY_V);
		context.waitTicks(3);
		context.takeScreenshot("stars_in_flight");
		press(InputConstants.KEY_Z);
		context.waitTicks(2);
		check(WildArtsClient.selectedSlot == 1, "Swap did not pick the second move");
		double before = server(ServerPlayer::getZ);
		press(InputConstants.KEY_V);
		context.waitTicks(25);
		double moved = server(ServerPlayer::getZ) - before;
		check(moved > 4, "The dash only moved the player " + moved);
	}

	private void quakeHitsNearbyMobs() {
		press(InputConstants.KEY_Z);
		command("execute at @p run summon minecraft:husk ~2 ~ ~ {Tags:[\"target\"]}");
		context.waitTicks(8);
		press(InputConstants.KEY_V);
		context.waitTicks(3);
		context.takeScreenshot("quake_stomp");
		check(targetHealth() < 20, "The quake did not hurt the husk");
		check(server(PlayerData::inCombat), "Hitting a mob should start a fight");
		command("kill @e[tag=target]");
	}

	/** So the menu test starts during a fight. */
	private void startFight() {
		// From the third slot, two swaps wrap around to the first.
		press(InputConstants.KEY_Z);
		context.waitTicks(2);
		press(InputConstants.KEY_Z);
		context.waitTicks(2);
		check(WildArtsClient.selectedSlot == 0, "Swap should return to the first slot");
		command("execute at @p run summon minecraft:husk ~ ~ ~3 {NoAI:1b,Tags:[\"target\"]}");
		context.waitTicks(8);
		press(InputConstants.KEY_V);
		context.waitTicks(8);
		command("kill @e[tag=target]");
	}

	private void menuEquipsAndLocksInCombat() {
		context.getInput().pressKey(InputConstants.KEY_K);
		context.waitForScreen(MoveScreen.class);
		context.waitTicks(3);
		context.takeScreenshot("menu_locked");
		context.waitTicks(110);
		context.takeScreenshot("menu");
		// Slot 1 is selected. Clear it, then put the shuriken back.
		context.clickScreenButton("screen.wildarts.clear");
		context.waitTicks(5);
		check(client().slots().getFirst().isEmpty(), "Clear Slot did nothing");
		context.clickScreenButton("move.wildarts.tide_shuriken");
		context.waitTicks(5);
		check(client().slots().getFirst().equals("tide_shuriken"), "Clicking a move did not equip it");
		server(player -> {
			player.setAttached(PlayerData.MOVES, PlayerData.moves(player).equip(0, "quake_stomp"));
			return null;
		});
		context.waitTicks(5);
		check(client().slots().equals(List.of("quake_stomp", "gale_dash", "tide_shuriken", "cinder_burst")),
			"Moves should trade places: " + client().slots());
		context.clickScreenButton("gui.done");
		context.waitTicks(3);

		// With the second slot empty, Z goes from the first to the third.
		server(player -> {
			player.setAttached(PlayerData.MOVES, PlayerData.moves(player).equip(1, PlayerMoves.EMPTY_SLOT));
			return null;
		});
		context.waitTicks(5);
		press(InputConstants.KEY_Z);
		context.waitTicks(2);
		check(WildArtsClient.selectedSlot == 2, "Swap should skip the empty slot");
	}

	private void movesSurviveDeath() {
		PlayerMoves before = server(PlayerData::moves);
		command("gamerule minecraft:immediate_respawn true");
		command("kill @p");
		context.waitTicks(40);
		check(server(PlayerData::moves).equals(before), "Dying lost the moves");
		check(client().equals(before), "The client lost the moves after dying");
	}
}

package wildarts.test;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import wildarts.move.Moves;
import wildarts.move.Move;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.client.MoveScreen;

/** The move menu with a real mouse and keyboard, at several window sizes. */
public class MenuTest extends MoveTest {
	@Override
	protected void play() {
		// The panel below the cards shows two lines, which are 296 wide in the smallest window.
		for (Move move : Moves.all()) {
			int lines = context.computeOnClient(minecraft -> minecraft.font.split(move.chance() == 0 ? move.description()
				: move.description().copy().append(" ").append(move.chanceText()).append("."), 296).size());
			System.out.println("MENU " + move.id() + " needs " + lines + " lines");
			check(lines <= 2, move.id() + " has a description that gets cut off");
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			prepare(world);
			learn("tide_shuriken", "gale_dash", "quake_stomp", "cinder_burst");
			open();
			stars("tide_shuriken", 30);
			stars("quake_stomp", 9);
			pointAt("Quake Stomp");
			context.takeScreenshot("cards");
			pointAt("Tide Shuriken");
			context.takeScreenshot("mastered");
			pointAt("???");
			context.takeScreenshot("unknown_card");

			// Pick the second slot, then a card that is already in the first.
			click("Slot 2: Gale Dash");
			click("Tide Shuriken");
			checkSlots("gale_dash", "tide_shuriken", "quake_stomp", "cinder_burst");
			context.takeScreenshot("equipped");
			click("???");
			checkSlots("gale_dash", "tide_shuriken", "quake_stomp", "cinder_burst");
			click("Clear Slot");
			checkSlots("gale_dash", "", "quake_stomp", "cinder_burst");

			// Learning while the menu is open lights up the card.
			learn("tide_shuriken", "gale_dash", "quake_stomp", "cinder_burst", "rime_shard", "arc_bolt");
			click("Rime Shard");
			checkSlots("tide_shuriken", "rime_shard", "quake_stomp", "cinder_burst");
			click("Done");
			check(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "Done did not close the menu");

			smallWindow();
			fightLocksCards();
		}
	}

	/** At 640 by 480 the cards don't all fit, so they scroll. */
	private void smallWindow() {
		context.getInput().resizeWindow(640, 480);
		context.waitTicks(5);
		open();
		context.takeScreenshot("small");
		check(!onScreen("Arc Bolt"), "Every card fits, so this does not test scrolling");
		pointAt("Gale Dash");
		for (int i = 0; i < 6; i++) {
			context.getInput().scroll(-1);
			context.waitTicks(2);
		}
		context.waitTicks(10);
		check(onScreen("Arc Bolt"), "Scrolling did not reach the last card");
		context.takeScreenshot("small_scrolled");
		click("Arc Bolt");
		check(client().slots().contains("arc_bolt"), "Clicking a scrolled card did not equip it");
		click("<");
		click("<");
		context.waitTicks(10);
		check(onScreen("Tide Shuriken"), "The arrow did not scroll back");

		// Tab moves through the cards, and brings them into view.
		boolean reached = false;
		for (int i = 0; i < 16 && !reached; i++) {
			press(InputConstants.KEY_TAB);
			context.waitTicks(1);
			reached = context.computeOnClient(minecraft -> minecraft.gui.screen().getFocused() instanceof AbstractWidget widget
				&& widget.getMessage().getString().equals("Cinder Burst"));
		}
		check(reached, "Tab never reached Cinder Burst");
		context.waitTicks(10);
		check(onScreen("Cinder Burst"), "The focused card is out of view");
		context.takeScreenshot("small_keyboard");
		press(InputConstants.KEY_RETURN);
		context.waitTicks(5);
		check(client().slots().getFirst().equals("cinder_burst"), "Enter did not equip the focused card: " + client().slots());
		press(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		context.getInput().resizeWindow(1280, 720);
		context.waitTicks(5);
	}

	private void fightLocksCards() {
		List<String> before = client().slots();
		command("execute at @p run summon minecraft:husk ~ ~ ~2 {NoAI:1b,Tags:[\"target\"]}");
		context.waitTicks(10);
		press(InputConstants.KEY_V);
		context.waitTicks(10);
		check(server(PlayerData::inCombat), "The fight did not start");
		open();
		check(context.computeOnClient(minecraft -> PlayerData.inCombat(minecraft.player)), "The fight ended too soon");
		click("Rime Shard");
		context.takeScreenshot("locked");
		check(client().slots().equals(before), "Moves changed during a fight");
		context.waitTicks(110);
		click("Rime Shard");
		check(client().slots().getFirst().equals("rime_shard"), "The menu stayed locked after the fight");
		press(InputConstants.KEY_ESCAPE);
	}

	private void learn(String... moves) {
		server(player -> {
			PlayerMoves all = PlayerMoves.NONE;
			for (String move : moves) {
				all = all.learn(move);
			}
			player.setAttached(PlayerData.MOVES, all);
			return null;
		});
		context.waitTicks(5);
	}

	private void stars(String move, int extraScrolls) {
		server(player -> {
			PlayerMoves all = PlayerData.moves(player);
			for (int i = 0; i < extraScrolls; i++) {
				all = all.addScroll(move);
			}
			player.setAttached(PlayerData.MOVES, all);
			return null;
		});
		context.waitTicks(5);
	}

	private void open() {
		press(InputConstants.KEY_K);
		context.waitForScreen(MoveScreen.class);
		context.waitTicks(15);
	}

	private void checkSlots(String... moves) {
		check(client().slots().equals(List.of(moves)), "Wrong slots: " + client().slots());
	}

	/** The middle of the widget with this label, in window pixels. */
	private double[] find(String label) {
		return context.computeOnClient(minecraft -> {
			for (var child : minecraft.gui.screen().children()) {
				if (child instanceof AbstractWidget widget && widget.isVisible() && widget.getMessage().getString().equals(label)) {
					double scale = minecraft.getWindow().getGuiScale();
					return new double[] {(widget.getX() + widget.getWidth() / 2.0) * scale,
						(widget.getY() + widget.getHeight() / 2.0) * scale};
				}
			}
			throw new AssertionError("Nothing on the menu is called " + label);
		});
	}

	private boolean onScreen(String label) {
		double x = find(label)[0];
		return x > 0 && x < context.computeOnClient(minecraft -> minecraft.getWindow().getScreenWidth());
	}

	private void pointAt(String label) {
		double[] middle = find(label);
		context.getInput().setCursorPos(middle[0], middle[1]);
		context.waitTicks(8);
	}

	private void click(String label) {
		pointAt(label);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
	}
}

package wildarts.test;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.client.ClientSettings;
import wildarts.client.ClientSettings.Effects;
import wildarts.client.EffectsScreen;
import wildarts.client.MoveScreen;
import wildarts.client.WildArtsClient;
import wildarts.client.effect.MoveEffects;
import wildarts.move.Move;
import wildarts.move.Moves;

/** The effects of every move at every setting. They may only be for show: never change blocks, aim or damage. */
public class EffectsTest extends MoveTest {
	@Override
	protected void play() {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			prepare(world);
			command("weather clear");
			command("gamerule minecraft:send_command_feedback false");
			if ("models".equals(System.getProperty("wildarts.part"))) {
				model(Moves.TIDE_SHURIKEN, "tide_star");
				model(Moves.CINDER_BURST, "cinder");
				model(Moves.RIME_SHARD, "rime_shard");
				return;
			}
			// Two halves that run side by side, to save time.
			boolean full = "full".equals(System.getProperty("wildarts.part"));
			for (Effects effects : full ? List.of(Effects.FULL) : List.of(Effects.REDUCED, Effects.MINIMAL)) {
				context.runOnClient(minecraft -> ClientSettings.setEffects(effects));
				quake(effects);
				bolt(effects);
				flying(effects, Moves.TIDE_SHURIKEN, 2);
				flying(effects, Moves.CINDER_BURST, 2);
				flying(effects, Moves.RIME_SHARD, 2);
				ice(effects);
				vines(effects);
				shadow(effects);
				dash(effects);
			}
			context.runOnClient(minecraft -> ClientSettings.setEffects(Effects.FULL));
			if (full) {
				shake();
				screen();
			}
		}
	}

	private void quake(Effects effects) {
		equip(Moves.QUAKE_STOMP);
		summon("ravager", 3);
		camera(CameraType.THIRD_PERSON_BACK);
		List<BlockState> before = ground();
		press(InputConstants.KEY_V);
		context.waitTicks(4);
		picture(effects, "quake");
		check(shapes() == 1, "No shockwave at " + effects);
		context.waitTicks(8);
		picture(effects, "cracks");
		int cracks = context.computeOnClient(minecraft -> MoveEffects.cracks());
		check(cracks > 0 == (effects != Effects.MINIMAL), cracks + " cracks at " + effects);
		check(shapes() == 0, "The shockwave did not end at " + effects);
		context.waitTicks(80);
		check(context.computeOnClient(minecraft -> MoveEffects.cracks()) == 0, "The cracks did not go away");
		check(before.equals(ground()), "The cracks changed the ground");
		picture(effects, "after_cracks");
		camera(CameraType.FIRST_PERSON);
		clear();
	}

	private void bolt(Effects effects) {
		equip(Moves.ARC_BOLT);
		summon("ravager", 7);
		press(InputConstants.KEY_V);
		context.waitTicks(3);
		picture(effects, "bolt");
		check(shapes() == 1, shapes() + " bolts at " + effects);
		context.waitTicks(12);
		check(shapes() == 0, "The bolt did not end");
		clear();
	}

	private void flying(Effects effects, Move move, int hitAfter) {
		equip(move);
		summon("ravager", 9);
		press(InputConstants.KEY_V);
		context.waitTicks(2);
		picture(effects, move.id() + "_flying");
		context.waitTicks(hitAfter);
		picture(effects, move.id() + "_hit");
		context.waitTicks(2);
		picture(effects, move.id() + "_after");
		context.waitTicks(25);
		check(shapes() == 0, move.id() + " left something behind");
		clear();
	}

	/** Stops time while a shot is in the air, to look at it from behind and from the side. */
	private void model(Move move, String shot) {
		equip(move);
		press(InputConstants.KEY_V);
		context.waitTicks(2);
		command("tick freeze");
		context.waitTicks(10);
		command("gamemode spectator @p");
		look(shot, new Vec3(0, 0, -1.8), 0, 0, "behind");
		look(shot, new Vec3(1.8, 0, 0), 90, 0, "side");
		look(shot, new Vec3(1.2, 0.9, -1.2), 45, 28, "above");
		command("gamemode survival @p");
		command("tick unfreeze");
		context.waitTicks(65);
		command("tp @p ~ ~ ~ 0 0");
		context.waitTicks(3);
	}

	private void look(String shot, Vec3 offset, int turn, int down, String name) {
		Vec3 at = context.computeOnClient(minecraft -> {
			for (Entity entity : minecraft.level.entitiesForRendering()) {
				if (EntityType.getKey(entity.getType()).equals(Identifier.fromNamespaceAndPath("wildarts", shot))) {
					return entity.position().add(offset);
				}
			}
			return null;
		});
		check(at != null, "No " + shot + " in the air");
		command("tp @p " + at.x + " " + (at.y - 1.5) + " " + at.z + " " + turn + " " + down);
		context.waitTicks(4);
		context.takeScreenshot("model_" + shot + "_" + name);
	}

	private void ice(Effects effects) {
		equip(Moves.TIDE_SHURIKEN, Moves.RIME_SHARD);
		summon("zombie", 5);
		press(InputConstants.KEY_V);
		context.waitTicks(8);
		press(InputConstants.KEY_Z);
		context.waitTicks(2);
		press(InputConstants.KEY_V);
		context.waitTicks(16);
		picture(effects, "frozen");
		check(context.computeOnClient(minecraft -> MoveEffects.iceBlocks()) == 1, "No ice around a frozen target at " + effects);
		context.waitTicks(32);
		picture(effects, "ice_broken");
		check(context.computeOnClient(minecraft -> MoveEffects.iceBlocks()) == 0, "The ice did not break");
		clear();
	}

	private void vines(Effects effects) {
		equip(Moves.VINE_SNARE);
		summon("ravager", 7);
		press(InputConstants.KEY_V);
		context.waitTicks(3);
		picture(effects, "vines");
		check(shapes() == 1, shapes() + " sets of vines at " + effects);
		context.waitTicks(20);
		picture(effects, "snared");
		check(shapes() == 0, "The creeping vines did not end");
		check(context.computeOnClient(minecraft -> MoveEffects.vineWraps()) == 1, "No vines around a snared target at " + effects);
		context.waitTicks(45);
		check(context.computeOnClient(minecraft -> MoveEffects.vineWraps()) == 0, "The vines stayed around the target");
		clear();
	}

	private void shadow(Effects effects) {
		Vec3 start = server(player -> player.position());
		equip(Moves.SHADOW_STEP);
		// It looks at the player, who comes out behind it and looks back along the shadow.
		command("execute at @p run summon minecraft:husk ~ ~ ~8 {NoAI:1b,Rotation:[180f,0f],Tags:[\"target\"]}");
		context.waitTicks(6);
		camera(CameraType.THIRD_PERSON_BACK);
		press(InputConstants.KEY_V);
		context.waitTicks(2);
		picture(effects, "shadow");
		check(shapes() == 1, shapes() + " shadows at " + effects);
		context.waitTicks(3);
		picture(effects, "shadow_after");
		context.waitTicks(12);
		check(shapes() == 0, "The shadow did not end");
		camera(CameraType.FIRST_PERSON);
		server(player -> player.teleportTo(player.level(), start.x, start.y, start.z, java.util.Set.of(), 0, 0, true));
		clear();
	}

	private void dash(Effects effects) {
		equip(Moves.GALE_DASH);
		camera(CameraType.THIRD_PERSON_FRONT);
		press(InputConstants.KEY_V);
		context.waitTicks(7);
		picture(effects, "dash");
		check(shapes() == 1, "No wind trail at " + effects);
		context.waitTicks(25);
		check(shapes() == 0, "The wind trail did not end");
		camera(CameraType.FIRST_PERSON);
		command("tp @p ~ ~ ~-6 0 0");
		context.waitTicks(5);
	}

	/** The camera turns, but the player does not. */
	private void shake() {
		for (boolean on : new boolean[] {true, false}) {
			context.runOnClient(minecraft -> ClientSettings.setScreenShake(on));
			equip(Moves.QUAKE_STOMP);
			press(InputConstants.KEY_V);
			float most = 0;
			for (int tick = 0; tick < 12; tick++) {
				context.waitTick();
				most = Math.max(most, context.computeOnClient(minecraft ->
					Math.abs(minecraft.gameRenderer.mainCamera().xRot() - minecraft.player.getXRot())));
				check(context.computeOnClient(minecraft -> minecraft.player.getXRot() == 0 && minecraft.player.getYRot() == 0),
					"The shake moved the player's aim");
			}
			System.out.println("EFFECTS shake " + on + " turned the camera " + most + " degrees");
			check(on ? most > 0.2F && most < 2.5F : most == 0, "With shake " + on + ", the camera turned " + most);
			context.waitTicks(90);
		}
		context.runOnClient(minecraft -> ClientSettings.setScreenShake(true));
	}

	private void screen() {
		for (int[] size : new int[][] {{854, 480}, {640, 480}}) {
			context.getInput().resizeWindow(size[0], size[1]);
			context.waitTicks(5);
			press(InputConstants.KEY_K);
			context.waitForScreen(MoveScreen.class);
			context.waitTicks(10);
			context.takeScreenshot("menu_" + size[0]);
			click("Effects");
			context.waitForScreen(EffectsScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("settings_" + size[0]);
			click("Move effects: Full");
			click("Move effects: Reduced");
			click("Screen shake: ON");
			context.takeScreenshot("settings_changed_" + size[0]);
			context.runOnClient(minecraft -> ClientSettings.load());
			check(ClientSettings.effects() == Effects.MINIMAL && !ClientSettings.screenShake(), "The settings were not saved");
			click("Move effects: Minimal");
			click("Screen shake: OFF");
			click("Back");
			context.waitForScreen(MoveScreen.class);
			click("Done");
		}
		// A file someone broke by hand must not stop the game.
		for (String broken : List.of("{ oops", "", "{\"effects\": \"SPARKLY\"}")) {
			context.runOnClient(minecraft -> {
				try {
					Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("wildarts-client.json"), broken);
				} catch (java.io.IOException problem) {
					throw new AssertionError(problem);
				}
				ClientSettings.load();
			});
			check(ClientSettings.effects() == Effects.FULL && ClientSettings.screenShake(), "Broken settings gave " + ClientSettings.effects());
		}
		context.runOnClient(minecraft -> ClientSettings.setEffects(Effects.FULL));
	}

	private void click(String label) {
		double[] at = context.computeOnClient(minecraft -> {
			double scale = minecraft.getWindow().getGuiScale();
			return minecraft.gui.screen().children().stream()
				.filter(child -> child instanceof AbstractWidget widget && widget.getMessage().getString().equals(label))
				.map(child -> (AbstractWidget) child)
				.map(widget -> new double[] {(widget.getX() + widget.getWidth() / 2.0) * scale, (widget.getY() + widget.getHeight() / 2.0) * scale})
				.findFirst().orElse(null);
		});
		check(at != null, "No button says " + label);
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
	}

	private void picture(Effects effects, String name) {
		context.takeScreenshot(effects.name().toLowerCase(java.util.Locale.ROOT) + "_" + name);
	}

	private int shapes() {
		return context.computeOnClient(minecraft -> MoveEffects.shapes());
	}

	private List<BlockState> ground() {
		return server(player -> {
			List<BlockState> states = new ArrayList<>();
			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-9, -2, -9), player.blockPosition().offset(9, 2, 9))) {
				states.add(player.level().getBlockState(pos));
			}
			return states;
		});
	}

	private void camera(CameraType type) {
		context.runOnClient(minecraft -> minecraft.options.setCameraType(type));
	}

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

	private void summon(String mob, int ahead) {
		command("execute at @p run summon minecraft:" + mob + " ~ ~ ~" + ahead + " {NoAI:1b,OnGround:1b,Tags:[\"target\"]}");
		context.waitTicks(6);
	}

	private void clear() {
		server(player -> {
			player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.blockPosition()).inflate(40),
				entity -> entity.entityTags().contains("target")).forEach(LivingEntity::discard);
			return null;
		});
		context.waitTicks(5);
	}
}

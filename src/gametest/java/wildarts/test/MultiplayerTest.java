package wildarts.test;

import wildarts.ServerSettings;
import com.mojang.blaze3d.platform.InputConstants;
import wildarts.ModContent;
import wildarts.MoveNetworking.EquipMove;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.client.WildArtsClient;
import wildarts.move.Combo;
import wildarts.move.Move;
import wildarts.move.Moves;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Two real clients on a separate server. Alice attacks Bob, and Bob checks what reaches his game.
 * Combos and freezing have their own servers and players, so all parts can run at the same time.
 */
public class MultiplayerTest implements FabricClientGameTest {
	private static final String PART = System.getProperty("wildarts.part", "basics");
	private static final String ADDRESS = "127.0.0.1:" + switch (PART) {
		case "combos" -> 25600;
		case "freezes" -> 25601;
		default -> 25599;
	};
	/** Harmless effects that tell Bob what to do or watch for. */
	private static final String WALK = "luck";
	private static final String JUMP = "unluck";
	private static final String RAIN = "conduit_power";
	private static final String FROZEN_FIRST = "haste";
	private static final String ARC_ONLY = "night_vision";
	private static final String PVP_OFF = "dolphins_grace";
	private static final String SNARED = "slow_falling";
	private final List<String> problems = new ArrayList<>();
	private ClientGameTestContext context;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!"MultiplayerTest".equals(System.getProperty("wildarts.test"))) {
			return;
		}
		this.context = context;
		join();
		if (context.computeOnClient(minecraft -> minecraft.player.getScoreboardName()).equals("Alice")) {
			try {
				playAlice();
			} finally {
				command("stop");
				context.waitFor(minecraft -> minecraft.level == null, 400);
				backToTitle();
			}
		} else {
			playBob();
			leave();
			backToTitle();
		}
	}

	private void playAlice() {
		context.waitFor(minecraft -> bob(minecraft) != null, 1200);
		for (String setup : List.of("gamemode survival @a", "difficulty peaceful", "gamerule minecraft:pvp true", "weather clear",
			"fill -15 99 -15 15 99 15 stone", "fill -15 100 -15 15 106 15 air")) {
			command(setup);
		}
		facePlayers();

		// Alice learns everything, Bob learns one move. Neither should get the other's.
		command("item replace entity Bob weapon.mainhand with wildarts:rime_shard_scroll");
		for (Move move : Moves.all()) {
			command("item replace entity Alice weapon.mainhand with wildarts:" + move.id() + "_scroll");
			context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(ModContent.scroll(move)));
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			if (PART.equals("freezes") && move == Moves.CINDER_BURST) {
				// This server's file turns Cinder Burst off.
				check(!move.enabled(), "Alice's game does not know that Cinder Burst is turned off");
				context.waitTicks(20);
				check(!moves().knows(move.id()), "Alice learned a move that is turned off");
				check(context.computeOnClient(minecraft -> minecraft.player.getMainHandItem().getCount()) == 1, "The scroll was used up");
				System.out.println("MULTI a turned off move can't be learned");
				continue;
			}
			context.waitFor(minecraft -> PlayerData.moves(minecraft.player).knows(move.id()));
		}

		if (!PART.equals("basics")) {
			// Healing would hide part of the damage.
			command("gamerule minecraft:natural_health_regeneration false");
			if (PART.equals("combos")) {
				combos();
			} else {
				freezes();
			}
			command("effect give Bob glowing 30");
			context.waitFor(minecraft -> minecraft.level.players().size() == 1, 400);
			check(problems.isEmpty(), "" + problems);
			return;
		}

		// This server's file makes every star cost one scroll, and Quake Stomp half as strong and twice as slow.
		// Alice's own file still has the normal settings.
		check(ServerSettings.current().scrollsPerStar().equals(List.of(1, 1, 1, 1)) && Moves.QUAKE_STOMP.damage(1) == 3
			&& Moves.QUAKE_STOMP.cooldownTicks(1) == 320, "The server's settings never arrived: " + ServerSettings.current());
		command("item replace entity Alice weapon.mainhand with wildarts:gale_dash_scroll 4");
		context.waitFor(minecraft -> minecraft.player.getMainHandItem().getCount() == 4);
		for (int stars = 2; stars <= 5; stars++) {
			int expected = stars;
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			context.waitFor(minecraft -> PlayerData.moves(minecraft.player).level("gale_dash") == expected);
			context.waitTicks(6);
		}
		System.out.println("MULTI the server's star costs are used");

		for (Move move : List.of(Moves.TIDE_SHURIKEN, Moves.QUAKE_STOMP, Moves.CINDER_BURST, Moves.RIME_SHARD, Moves.ARC_BOLT, Moves.VINE_SNARE, Moves.SHADOW_STEP)) {
			float health = attackBob(move);
			check(health < 20, move.id() + " did not hurt Bob");
			check(move != Moves.QUAKE_STOMP || health == 17, "Quake Stomp ignored the server's damage: Bob has " + health);
			System.out.println("MULTI " + move.id() + " left Bob at " + health);
		}

		double behind = context.computeOnClient(minecraft -> minecraft.player.position().subtract(bob(minecraft).position()).dot(bob(minecraft).getLookAngle()));
		check(behind < -1, "Alice did not come out behind Bob: " + behind);
		System.out.println("MULTI Alice came out " + -behind + " blocks behind Bob");

		// Changing moves right after a hit must be refused by the server.
		context.runOnClient(minecraft -> ClientPlayNetworking.send(new EquipMove(0, "gale_dash")));
		context.waitTicks(15);
		check(moves().slots().getFirst().equals("shadow_step"), "The server let Alice change moves during a fight");

		equip(Moves.GALE_DASH);
		facePlayers();
		command("tp Alice 0 100 -10 0 0");
		context.waitTicks(20);
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(25);
		double z = context.computeOnClient(minecraft -> minecraft.player.getZ());
		check(z > -6, "The dash did not work on a server: z is " + z);

		command("gamerule minecraft:pvp false");
		for (Move move : List.of(Moves.TIDE_SHURIKEN, Moves.QUAKE_STOMP, Moves.CINDER_BURST, Moves.RIME_SHARD, Moves.ARC_BOLT, Moves.VINE_SNARE)) {
			float health = attackBob(move);
			check(health == 20, move.id() + " hurt Bob with PvP off");
			check(context.computeOnClient(minecraft -> !bob(minecraft).isOnFire()), move.id() + " burned Bob with PvP off");
		}
		// There is no one it may hit, so it does nothing at all.
		equip(Moves.SHADOW_STEP);
		facePlayers();
		context.waitTicks(10);
		double stood = context.computeOnClient(minecraft -> minecraft.player.getZ());
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(15);
		check(context.computeOnClient(minecraft -> bob(minecraft).getHealth() == 20 && Math.abs(minecraft.player.getZ() - stood) < 0.1
			&& PlayerData.cooldownLeft(minecraft.player, Moves.SHADOW_STEP) == 0), "Shadow Step worked with PvP off");
		System.out.println("MULTI PvP off is respected");

		PlayerMoves before = moves();
		leave();
		check(ServerSettings.current().scrollsPerStar().equals(ServerSettings.DEFAULT.scrollsPerStar()) && Moves.QUAKE_STOMP.damage(1) == 6,
			"The server's settings stayed after leaving");
		join();
		context.waitTicks(20);
		check(moves().equals(before), "Alice lost her moves after rejoining: " + moves());
		System.out.println("MULTI rejoin kept " + before);

		// Tells Bob to check his results and leave.
		command("effect give Bob glowing 30");
		context.waitFor(minecraft -> minecraft.level.players().size() == 1, 400);
	}

	private void playBob() {
		Set<EntityType<?>> seen = new HashSet<>();
		boolean[] felt = new boolean[2];
		Freezes walking = new Freezes();
		Freezes jumping = new Freezes();
		Freezes rain = new Freezes();
		Freezes pvpOff = new Freezes();
		Freezes frozenFirst = new Freezes();
		Freezes arcOnly = new Freezes();
		Freezes snared = new Freezes();
		for (int tick = 0; !context.computeOnClient(minecraft -> minecraft.player.hasEffect(MobEffects.GLOWING)); tick++) {
			check(tick < 9000, "Alice never finished");
			boolean learn = context.computeOnClient(minecraft -> {
				for (Entity entity : minecraft.level.entitiesForRendering()) {
					seen.add(entity.getType());
				}
				felt[0] |= minecraft.player.hasEffect(MobEffects.SLOWNESS);
				felt[1] |= minecraft.player.isOnFire();
				return minecraft.player.getMainHandItem().is(ModContent.scroll(Moves.RIME_SHARD));
			});
			walking.watch(WALK);
			jumping.watch(JUMP);
			rain.watch(RAIN);
			pvpOff.watch(PVP_OFF);
			frozenFirst.watch(FROZEN_FIRST);
			arcOnly.watch(ARC_ONLY);
			snared.watch(SNARED);
			if (learn) {
				context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			}
			context.waitTick();
		}
		if (PART.equals("combos")) {
			return;
		}
		if (PART.equals("freezes")) {
			System.out.println("MULTI paralysis: frozen first " + frozenFirst.paralyzed + " ticks, alone " + arcOnly.paralyzed
				+ " ticks, longest slowness " + rain.slowed);
			expect(frozenFirst.count == 1 && frozenFirst.paralyzed == 0, "Bob was paralyzed right after a freeze");
			expect(arcOnly.paralyzed > 15 && arcOnly.paralyzed <= 21, "Arc Bolt paralyzed Bob for " + arcOnly.paralyzed + " ticks");
			System.out.println("MULTI vines: " + snared + ", then paralyzed for " + snared.paralyzed);
			expect(snared.count == 1 && snared.longest > 15 && snared.longest <= 22 && snared.moved < 1.5, "Vine Snare on a walking player: " + snared);
			expect(snared.paralyzed == 0, "Bob was paralyzed right after a snare");
			expect(rain.slowed > 30 && rain.slowed <= 40, "Rime Shard slowed Bob for " + rain.slowed + " ticks");
			checkFreezes(walking, jumping, rain, pvpOff);
			return;
		}
		check(seen.containsAll(Set.of(ModContent.TIDE_STAR, ModContent.CINDER, ModContent.RIME_SHARD)), "Bob only saw " + seen);
		check(felt[0], "Bob was never slowed");
		check(felt[1], "Bob was never on fire");
		check(moves().learned().equals(List.of("rime_shard")), "Bob has the wrong moves: " + moves());
		System.out.println("MULTI Bob saw every projectile and has only his own move");
	}

	private void checkFreezes(Freezes walking, Freezes jumping, Freezes rain, Freezes pvpOff) {
		System.out.println("MULTI freezes: walking " + walking + ", jumping " + jumping + ", rain " + rain + ", PvP off " + pvpOff);
		expect(walking.count == 1 && walking.longest <= 22, "Deep Freeze on a walking player: " + walking);
		expect(walking.moved < rain.moved + 0.3, "A frozen player could still walk: " + walking);
		expect(jumping.count == 1, "Deep Freeze on a jumping player: " + jumping);
		expect(rain.count == 2, "Three Rime Shards in the rain should freeze a player twice: " + rain);
		expect(pvpOff.count == 0, "Bob was frozen with PvP off");
		check(problems.isEmpty(), "" + problems);
	}

	/** Every combo that hurts, on another player. */
	private void combos() {
		near(comboOnBob(Moves.TIDE_SHURIKEN, Moves.ARC_BOLT, 10, ""), 9 + 9, "Surge");
		near(comboOnBob(Moves.TIDE_SHURIKEN, Moves.VINE_SNARE, 10, ""), 9 + 4.5F, "Overgrowth");
		float brushfire = comboOnBob(Moves.VINE_SNARE, Moves.CINDER_BURST, 6, "");
		System.out.println("MULTI Brushfire did " + brushfire);
		// 3 from the vines, then 3 a shot. Players get out after a second, so the last shot usually does the normal 2.
		expect(brushfire >= 11 && brushfire <= 13, "Brushfire did " + brushfire);
		near(comboOnBob(Moves.RIME_SHARD, Moves.QUAKE_STOMP, 16, ""), 5 + 9, "Shatter");
		float wildfire = comboOnBob(Moves.CINDER_BURST, Moves.GALE_DASH, 16, "");
		System.out.println("MULTI Wildfire did " + wildfire);
		expect(wildfire >= 9 && wildfire <= 14, "Wildfire did " + wildfire);

		// How hard the strongest version hits someone in armor.
		for (Move move : List.of(Moves.TIDE_SHURIKEN, Moves.ARC_BOLT)) {
			command("item replace entity Alice weapon.mainhand with wildarts:" + move.id() + "_scroll 4");
			for (int stars = 2; stars <= 5; stars++) {
				int expected = stars;
				context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
				context.waitFor(minecraft -> PlayerData.moves(minecraft.player).level(move.id()) == expected);
				context.waitTicks(6);
			}
		}
		for (String metal : List.of("iron", "diamond")) {
			for (String[] piece : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
				command("item replace entity Bob armor." + piece[0] + " with minecraft:" + metal + "_" + piece[1]);
			}
			System.out.println("MULTI 5 star Surge through " + metal + " armor did "
				+ comboOnBob(Moves.TIDE_SHURIKEN, Moves.ARC_BOLT, 10, ""));
		}
	}

	/** Bob's own game checks the results, because only he knows his effects. */
	private void freezes() {
		comboOnBob(Moves.TIDE_SHURIKEN, Moves.RIME_SHARD, 10, WALK);
		comboOnBob(Moves.TIDE_SHURIKEN, Moves.RIME_SHARD, 10, JUMP);

		// Rain keeps Bob wet, so nothing but the mod's own limit stops one freeze after another.
		equip(Moves.RIME_SHARD);
		command("weather rain");
		context.waitTicks(40);
		resetBob(Moves.RIME_SHARD, 3);
		command("effect give Bob " + RAIN + " 60");
		for (int shot = 0; shot < 3; shot++) {
			facePlayers();
			context.waitFor(minecraft -> PlayerData.cooldownLeft(minecraft.player, Moves.RIME_SHARD) == 0, 400);
			boolean hint = context.computeOnClient(minecraft -> Combo.ready(Moves.RIME_SHARD, bob(minecraft)) == Combo.FREEZE);
			expect(hint == (shot != 1), "Shot " + shot + " in the rain has the wrong Deep Freeze hint: " + hint);
			context.getInput().pressKey(InputConstants.KEY_V);
			context.waitTicks(12);
		}
		// Freezing protects from paralysis for a while. Without it, Arc Bolt paralyzes, because luck is set to 100% here.
		comboOnBob(Moves.RIME_SHARD, Moves.ARC_BOLT, 10, FROZEN_FIRST);
		equip(Moves.ARC_BOLT);
		resetBob(Moves.ARC_BOLT, 3);
		command("effect give Bob " + ARC_ONLY + " 8");
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(30);

		// Long enough that Bob could be held again. The rain makes this Overgrowth, which must not hold a player longer. After the vines, Arc Bolt can't paralyze him.
		context.waitTicks(100);
		comboOnBob(Moves.VINE_SNARE, Moves.ARC_BOLT, 10, SNARED);
		// Stops Bob before he walks off the edge.
		command("effect clear Bob");
		equip(Moves.RIME_SHARD);

		command("gamerule minecraft:pvp false");
		// Long enough that Bob could be frozen again.
		context.waitTicks(100);
		resetBob(Moves.RIME_SHARD, 3);
		command("effect give Bob " + PVP_OFF + " 60");
		context.getInput().pressKey(InputConstants.KEY_V);
		context.waitTicks(30);
		expect(context.computeOnClient(minecraft -> bob(minecraft).getHealth()) == 20, "Rime Shard hurt Bob with PvP off");
	}

	/** Uses one move and then another on Bob. Returns how much health he lost in all. */
	private float comboOnBob(Move first, Move second, int gap, String signal) {
		equip(first);
		context.runOnClient(minecraft -> ClientPlayNetworking.send(new EquipMove(1, second.id())));
		context.waitFor(minecraft -> PlayerData.moves(minecraft.player).slots().get(1).equals(second.id()));
		// The first hit pushes Bob back about two blocks, and these two moves only reach about four.
		resetBob(first, second == Moves.QUAKE_STOMP || second == Moves.GALE_DASH ? 1.8 : 3);
		context.waitFor(minecraft -> PlayerData.cooldownLeft(minecraft.player, second) == 0, 400);
		if (!signal.isEmpty()) {
			command("effect give Bob " + signal + " 8");
		}
		float lost = 0;
		float health = 20;
		for (int tick = 0; tick < gap + 25; tick++) {
			if (tick == 0 || tick == gap) {
				int slot = tick == 0 ? 0 : 1;
				if (slot == 1) {
					expect(context.computeOnClient(minecraft -> Combo.ready(second, bob(minecraft)) != null),
						"Alice's game shows no combo on Bob for " + second.id());
					context.takeScreenshot("bob_ready_" + second.id());
				}
				System.out.println("MULTI " + (slot == 0 ? first : second).id() + " with Bob " + context.computeOnClient(minecraft ->
					bob(minecraft).distanceTo(minecraft.player) + " blocks away, on the ground: " + bob(minecraft).onGround()));
				context.runOnClient(minecraft -> WildArtsClient.selectedSlot = slot);
				context.getInput().pressKey(InputConstants.KEY_V);
			}
			context.waitTick();
			float now = context.computeOnClient(minecraft -> bob(minecraft).getHealth());
			lost += Math.max(0, health - now);
			health = now;
		}
		context.runOnClient(minecraft -> WildArtsClient.selectedSlot = 0);
		return lost;
	}

	private void resetBob(Move move, double distance) {
		command("effect clear Bob");
		command("effect give Bob instant_health 1 10");
		facePlayers();
		command("tp Bob 0 100 " + distance + " 180 0");
		context.waitTicks(5);
		context.waitFor(minecraft -> bob(minecraft).getHealth() == 20 && !bob(minecraft).isOnFire()
			&& PlayerData.cooldownLeft(minecraft.player, move) == 0, 400);
	}

	/** Notes a problem and carries on, so one run finds all of them. */
	private void expect(boolean passed, String message) {
		if (!passed) {
			System.out.println("MULTI PROBLEM " + message);
			problems.add(message);
		}
	}

	private void near(float actual, float expected, String what) {
		System.out.println("MULTI " + what + " did " + actual);
		expect(Math.abs(actual - expected) < 0.3F, what + " did " + actual + " instead of " + expected);
	}

	/** Bob's record of being frozen while Alice's signal effect is on him. */
	private class Freezes {
		private int count;
		private int longest;
		private int ticks;
		private int paralyzed;
		private int slowed;
		private double moved;
		private Vec3 start;

		private void watch(String signal) {
			boolean[] now = context.computeOnClient(minecraft -> {
				Player player = minecraft.player;
				boolean active = player.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().is(Identifier.withDefaultNamespace(signal)));
				MobEffectInstance slow = player.getEffect(MobEffects.SLOWNESS);
				boolean frozen = active && slow != null && slow.getAmplifier() == 9;
				if (active && slow != null && slow.getAmplifier() == 5) {
					paralyzed++;
				}
				if (active && slow != null && slow.getAmplifier() == 2) {
					slowed = Math.max(slowed, slow.getDuration());
				}
				if (frozen) {
					if (start == null) {
						start = player.position();
						count++;
						ticks = 0;
					}
					longest = Math.max(longest, ++ticks);
					moved = Math.max(moved, player.position().subtract(start).horizontalDistance());
				} else {
					start = null;
				}
				return new boolean[] {active};
			});
			// Bob tries to get away while the signal is on.
			if (signal.equals(WALK) || signal.equals(SNARED) || signal.equals(JUMP)) {
				if (now[0] != trying) {
					trying = now[0];
					hold(InputConstants.KEY_W, trying);
					if (signal.equals(JUMP)) {
						hold(InputConstants.KEY_SPACE, trying);
					}
				}
			}
		}

		private boolean trying;

		private void hold(int key, boolean down) {
			if (down) {
				context.getInput().holdKey(key);
			} else {
				context.getInput().releaseKey(key);
			}
		}

		@Override
		public String toString() {
			return count + " times, longest " + longest + " ticks, moved " + moved;
		}
	}

	/** Uses a move on Bob and returns the lowest health he dropped to. */
	private float attackBob(Move move) {
		equip(move);
		command("effect clear Bob");
		command("effect give Bob instant_health 1 10");
		facePlayers();
		context.waitFor(minecraft -> bob(minecraft).getHealth() == 20 && !bob(minecraft).isOnFire()
			&& PlayerData.cooldownLeft(minecraft.player, move) == 0, 400);
		context.getInput().pressKey(InputConstants.KEY_V);
		float lowest = 20;
		for (int tick = 0; tick < 20; tick++) {
			context.waitTick();
			lowest = Math.min(lowest, context.computeOnClient(minecraft -> bob(minecraft).getHealth()));
			if (tick == 3) {
				context.takeScreenshot("bob_" + move.id());
			}
		}
		check(context.computeOnClient(minecraft -> PlayerData.cooldownLeft(minecraft.player, move)) > 0,
			move.id() + " was never used");
		return lowest;
	}

	/** Waits for the fight to end, then puts a move in the selected first slot. */
	private void equip(Move move) {
		context.waitFor(minecraft -> !PlayerData.inCombat(minecraft.player), 400);
		context.waitTicks(5);
		context.runOnClient(minecraft -> {
			WildArtsClient.selectedSlot = 0;
			ClientPlayNetworking.send(new EquipMove(0, move.id()));
		});
		context.waitFor(minecraft -> PlayerData.moves(minecraft.player).slots().getFirst().equals(move.id()));
	}

	private void facePlayers() {
		command("tp Alice 0 100 0 0 0");
		command("tp Bob 0 100 3 180 0");
		context.waitTicks(20);
	}

	private void leave() {
		context.runOnClient(minecraft -> minecraft.player.connection.getConnection().disconnect(Component.literal("Leaving")));
		context.waitFor(minecraft -> minecraft.level == null, 200);
		context.waitTicks(10);
	}

	private void backToTitle() {
		context.setScreen(TitleScreen::new);
		context.waitTicks(5);
	}

	/** Keeps trying, because the server may still be starting. */
	private void join() {
		for (int attempt = 0; attempt < 60; attempt++) {
			context.runOnClient(minecraft -> {
				minecraft.gui.setScreen(new TitleScreen());
				ConnectScreen.startConnecting(minecraft.gui.screen(), minecraft, ServerAddress.parseString(ADDRESS),
					new ServerData("Test", ADDRESS, ServerData.Type.OTHER), false, null);
			});
			for (int tick = 0; tick < 100; tick++) {
				context.waitTick();
				if (context.computeOnClient(minecraft -> minecraft.player != null && minecraft.gui.screen() == null)) {
					context.waitTicks(20);
					return;
				}
				if (context.computeOnClient(minecraft -> !(minecraft.gui.screen() instanceof ConnectScreen) && minecraft.level == null)) {
					break;
				}
			}
			context.waitTicks(20);
		}
		throw new AssertionError("Could not join the server");
	}

	private PlayerMoves moves() {
		return context.computeOnClient(minecraft -> PlayerData.moves(minecraft.player));
	}

	private void command(String command) {
		context.runOnClient(minecraft -> minecraft.player.connection.sendCommand(command));
		context.waitTicks(2);
	}

	private static Player bob(Minecraft minecraft) {
		return minecraft.level.players().stream().filter(player -> player != minecraft.player).findFirst().orElse(null);
	}

	private static void check(boolean passed, String message) {
		MoveTest.check(passed, message);
	}
}

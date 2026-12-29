package wildarts.test;

import wildarts.PlayerData;
import wildarts.PlayerMoves;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/** Shared tools for playing the mod in a real world with real key presses. */
abstract class MoveTest implements FabricClientGameTest {
	protected ClientGameTestContext context;
	protected TestSingleplayerContext world;

	/** Each half of the tests runs in its own Minecraft, chosen by a setting in build.gradle. */
	@Override
	public final void runTest(ClientGameTestContext context) {
		if (getClass().getSimpleName().equals(System.getProperty("wildarts.test"))) {
			this.context = context;
			play();
		}
	}

	protected abstract void play();

	protected void prepare(TestSingleplayerContext world) {
		this.world = world;
		context.waitTicks(60);
		command("gamemode survival @p");
		command("difficulty normal");
		command("fill ~-12 ~-1 ~-12 ~12 ~-1 ~12 minecraft:stone");
		command("fill ~-12 ~ ~-12 ~12 ~6 ~12 minecraft:air");
		command("effect give @p minecraft:resistance infinite 4 true");
		command("tp @p ~ ~ ~ 0 0");
		context.waitTicks(10);
	}

	protected float targetHealth() {
		return server(player -> player.level().getEntitiesOfClass(LivingEntity.class,
			new AABB(player.blockPosition()).inflate(30), entity -> entity.entityTags().contains("target"))
			.stream().findFirst().map(LivingEntity::getHealth).orElse(0F));
	}

	protected PlayerMoves client() {
		return context.computeOnClient(minecraft -> PlayerData.moves(minecraft.player));
	}

	protected <T> T server(Function<ServerPlayer, T> action) {
		return world.getServer().computeOnServer(server -> action.apply(server.getPlayerList().getPlayers().getFirst()));
	}

	protected void press(int key) {
		context.getInput().pressKey(key);
	}

	protected void command(String command) {
		world.getServer().runCommand(command.startsWith("fill") || command.startsWith("tp") ? "execute at @p run " + command : command);
	}

	protected static void check(boolean passed, String message) {
		if (!passed) {
			throw new AssertionError(message);
		}
	}
}

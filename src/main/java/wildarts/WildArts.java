package wildarts;

import wildarts.move.Marks;
import wildarts.move.Moves;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;

/** Starts the parts of the mod that both the game and a server need. */
public class WildArts implements ModInitializer {
	public static final String MOD_ID = "wildarts";

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		Moves.register();
		ServerSettings.load();
		MoveEnabledCondition.register();
		ModContent.register();
		MoveSound.register();
		ScrollLoot.register();
		DelayedActions.register();
		PlayerData.register();
		Marks.register();
		MoveNetworking.register();
	}
}

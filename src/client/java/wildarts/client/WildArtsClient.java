package wildarts.client;

import wildarts.MoveNetworking.Callout;
import wildarts.client.effect.MoveEffects;
import wildarts.client.effect.CinderRenderer;
import wildarts.client.effect.RimeShardRenderer;
import wildarts.client.effect.TideStarRenderer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import wildarts.ServerSettings;
import wildarts.MoveNetworking.SyncSettings;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import wildarts.move.Move;
import wildarts.MoveScrollItem;
import net.minecraft.network.chat.Component;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.ChatFormatting;
import com.mojang.blaze3d.platform.InputConstants;
import wildarts.ModContent;
import wildarts.MoveNetworking.UseMove;
import wildarts.PlayerData;
import wildarts.PlayerMoves;
import wildarts.move.Moves;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Keys, HUD and rendering: the parts only a player's game needs. */
public class WildArtsClient implements ClientModInitializer {
	private static final String KEYS = "key.category.wildarts.moves";

	/** The slot the use key fires, from 0 to 3. */
	public static int selectedSlot;

	@Override
	public void onInitializeClient() {
		KeyMapping useKey = key("use", InputConstants.KEY_V);
		KeyMapping swapKey = key("swap", InputConstants.KEY_Z);
		KeyMapping menuKey = key("menu", InputConstants.KEY_K);

		ClientTickEvents.END_CLIENT_TICK.register(AimHints::update);
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.player == null) {
				return;
			}
			while (swapKey.consumeClick()) {
				selectNextMove(PlayerData.moves(minecraft.player));
			}
			while (useKey.consumeClick()) {
				useSelectedMove(minecraft);
			}
			while (menuKey.consumeClick()) {
				minecraft.setScreen(new MoveScreen());
			}
		});

		HudRenderCallback.EVENT.register(new MoveHud());
		HudRenderCallback.EVENT.register(new CalloutHud());
		ClientPlayNetworking.registerGlobalReceiver(Callout.TYPE, (payload, context) -> CalloutHud.show(payload.id()));
		// Shows how far the player holding the scroll has got with its move.
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player != null && stack.getItem() instanceof MoveScrollItem scroll) {
				lines.add(Component.literal(Move.stars(PlayerData.moves(player).level(scroll.move().id()))).withStyle(ChatFormatting.YELLOW));
				lines.add(MoveScreen.nextLevel(PlayerData.moves(player), scroll.move()).copy().withStyle(ChatFormatting.DARK_GRAY));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(SyncSettings.TYPE,
			(payload, context) -> ServerSettings.useFromServer(payload.settings()));
		ClientPlayConnectionEvents.DISCONNECT.register((connection, minecraft) -> ServerSettings.reset());
		ClientSettings.load();
		MoveEffects.register();
		registerRenderers();
	}

	private static KeyMapping key(String name, int key) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.wildarts." + name, key, KEYS));
	}

	/** Skips empty slots, and moves the server turned off. */
	private static void selectNextMove(PlayerMoves moves) {
		for (int step = 1; step <= PlayerMoves.SLOT_COUNT; step++) {
			int slot = (selectedSlot + step) % PlayerMoves.SLOT_COUNT;
			Move move = Moves.get(moves.slots().get(slot));
			if (move != null && move.enabled()) {
				selectedSlot = slot;
				return;
			}
		}
	}

	private static void useSelectedMove(Minecraft minecraft) {
		if (ClientPlayNetworking.canSend(UseMove.TYPE)) {
			ClientPlayNetworking.send(new UseMove(selectedSlot));
		}
	}

	private static void registerRenderers() {
		EntityRendererRegistry.register(ModContent.TIDE_STAR, TideStarRenderer::new);
		EntityRendererRegistry.register(ModContent.CINDER, CinderRenderer::new);
		EntityRendererRegistry.register(ModContent.RIME_SHARD, RimeShardRenderer::new);
	}
}

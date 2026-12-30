package wildarts;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import wildarts.move.Move;
import wildarts.move.Moves;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * The two requests a player's game can send, and what the server sends back.
 * The server checks both requests, since a client could be modified.
 */
public final class MoveNetworking {
	private MoveNetworking() {
	}

	/** "Use the move in this slot." */
	public record UseMove(int slot) implements CustomPacketPayload {
		public static final Type<UseMove> TYPE = new Type<>(WildArts.id("use_move"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UseMove> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, UseMove::slot, UseMove::new);

		@Override
		public Type<UseMove> type() {
			return TYPE;
		}
	}

	/** "Put this move in this slot." An empty move clears the slot. */
	public record EquipMove(int slot, String move) implements CustomPacketPayload {
		public static final Type<EquipMove> TYPE = new Type<>(WildArts.id("equip_move"));
		public static final StreamCodec<RegistryFriendlyByteBuf, EquipMove> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, EquipMove::slot, ByteBufCodecs.stringUtf8(64), EquipMove::move, EquipMove::new);

		@Override
		public Type<EquipMove> type() {
			return TYPE;
		}
	}

	/** "Show this word." The ID of a combo or matchup, sent to the player whose move just hit. */
	public record Callout(String id) implements CustomPacketPayload {
		public static final Type<Callout> TYPE = new Type<>(WildArts.id("callout"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Callout> CODEC =
			StreamCodec.composite(ByteBufCodecs.stringUtf8(64), Callout::id, Callout::new);

		@Override
		public Type<Callout> type() {
			return TYPE;
		}
	}

	/** "This server uses these settings." Sent when a player joins. */
	public record SyncSettings(ServerSettings settings) implements CustomPacketPayload {
		public static final Type<SyncSettings> TYPE = new Type<>(WildArts.id("settings"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SyncSettings> CODEC =
			StreamCodec.composite(ServerSettings.CODEC, SyncSettings::settings, SyncSettings::new);

		@Override
		public Type<SyncSettings> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(SyncSettings.TYPE, SyncSettings.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Callout.TYPE, Callout.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MoveEffect.TYPE, MoveEffect.CODEC);
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> {
			if (ServerPlayNetworking.canSend(connection.getPlayer(), SyncSettings.TYPE)) {
				ServerPlayNetworking.send(connection.getPlayer(), new SyncSettings(ServerSettings.current()));
			}
		});
		PayloadTypeRegistry.serverboundPlay().register(UseMove.TYPE, UseMove.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(EquipMove.TYPE, EquipMove.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(UseMove.TYPE,
			(payload, context) -> useMove(context.player(), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(EquipMove.TYPE,
			(payload, context) -> equipMove(context.player(), payload.slot(), payload.move()));
	}

	private static void useMove(ServerPlayer player, int slot) {
		if (!isSlot(slot) || !player.isAlive() || player.isSpectator()) {
			return;
		}
		Move move = Moves.get(PlayerData.moves(player).slots().get(slot));
		if (move != null && !move.enabled()) {
			player.sendOverlayMessage(Component.translatable("message.wildarts.turned_off", move.displayName()));
			return;
		}
		if (move == null || PlayerData.cooldownLeft(player, move) > 0) {
			return;
		}
		if (move.perform(player.level(), player, PlayerData.moves(player).level(move.id()))) {
			PlayerData.startCooldown(player, move);
		}
	}

	private static void equipMove(ServerPlayer player, int slot, String move) {
		PlayerMoves moves = PlayerData.moves(player);
		boolean allowed = move.equals(PlayerMoves.EMPTY_SLOT) || moves.knows(move) && ServerSettings.move(move).enabled();
		if (!isSlot(slot) || !allowed) {
			return;
		}
		if (PlayerData.inCombat(player)) {
			player.sendOverlayMessage(Component.translatable("message.wildarts.in_combat"));
			return;
		}
		player.setAttached(PlayerData.MOVES, moves.equip(slot, move));
	}

	private static boolean isSlot(int slot) {
		return slot >= 0 && slot < PlayerMoves.SLOT_COUNT;
	}
}

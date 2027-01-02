package wildarts;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * "Show this effect here." Sent to every player close enough to see it. Each player's game draws it in its own way,
 * so it can follow that player's settings. Effects are only for show: they never change the world or hurt anything.
 */
public record MoveEffect(Kind kind, int entity, Vec3 from, Vec3 to, float size) implements CustomPacketPayload {
	private static final double SEEN_FROM = 64;

	public enum Kind {
		/** Size is how far the move reaches. */
		QUAKE,
		/** Lightning between two points. */
		BOLT,
		/** Follows the entity. */
		DASH,
		SPLASH,
		EMBERS,
		/** Size is how far the ice reaches. */
		ICE,
		/** Vines along the ground between two points. */
		VINES,
		/** From where a player vanished to where they came out. */
		SHADOW
	}

	private static final StreamCodec<ByteBuf, Vec3> POSITION = StreamCodec.composite(
		ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

	public static final Type<MoveEffect> TYPE = new Type<>(WildArts.id("effect"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MoveEffect> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT.map(number -> Kind.values()[Math.floorMod(number, Kind.values().length)], Kind::ordinal), MoveEffect::kind,
		ByteBufCodecs.VAR_INT, MoveEffect::entity,
		POSITION, MoveEffect::from,
		POSITION, MoveEffect::to,
		ByteBufCodecs.FLOAT, MoveEffect::size,
		MoveEffect::new);

	@Override
	public Type<MoveEffect> type() {
		return TYPE;
	}

	public static void show(ServerLevel level, Kind kind, Vec3 at, double size) {
		send(level, new MoveEffect(kind, 0, at, at, (float) size));
	}

	public static void line(ServerLevel level, Kind kind, Vec3 from, Vec3 to) {
		send(level, new MoveEffect(kind, 0, from, to, 0));
	}

	public static void follow(ServerLevel level, Kind kind, Entity entity) {
		send(level, new MoveEffect(kind, entity.getId(), entity.position(), entity.position(), 0));
	}

	private static void send(ServerLevel level, MoveEffect effect) {
		for (ServerPlayer player : PlayerLookup.around(level, effect.from, SEEN_FROM)) {
			if (ServerPlayNetworking.canSend(player, TYPE)) {
				ServerPlayNetworking.send(player, effect);
			}
		}
	}
}

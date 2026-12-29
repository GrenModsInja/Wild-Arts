package wildarts;

import com.mojang.serialization.Codec;
import wildarts.move.Move;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** What the mod remembers about each player. The server owns it and sends it to that player only. */
public final class PlayerData {
	private static final int COMBAT_TICKS = 100;

	public static final AttachmentType<PlayerMoves> MOVES = AttachmentRegistry.create(
		WildArts.id("moves"), builder -> builder
			.persistent(PlayerMoves.CODEC)
			.copyOnDeath()
			.syncWith(PlayerMoves.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** The game time when each move can be used again. Saved, so leaving and rejoining does not reset it. */
	public static final AttachmentType<Map<String, Long>> COOLDOWNS = AttachmentRegistry.create(
		WildArts.id("cooldowns"), builder -> builder
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.LONG))
			.copyOnDeath()
			.syncWith(ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG),
				AttachmentSyncPredicate.targetOnly()));

	/** The game time when the player's current fight counts as over. */
	public static final AttachmentType<Long> COMBAT_UNTIL = AttachmentRegistry.create(
		WildArts.id("combat_until"), builder -> builder
			.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

	private PlayerData() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damage, blocked) -> {
			Entity attacker = source.getEntity();
			if (attacker instanceof LivingEntity && attacker != victim) {
				enterCombat(victim);
				enterCombat(attacker);
			}
		});
	}

	private static void enterCombat(Entity entity) {
		if (entity instanceof ServerPlayer player) {
			player.setAttached(COMBAT_UNTIL, player.level().getGameTime() + COMBAT_TICKS);
		}
	}

	public static PlayerMoves moves(Player player) {
		return player.getAttachedOrElse(MOVES, PlayerMoves.NONE);
	}

	public static boolean inCombat(Player player) {
		return player.getAttachedOrElse(COMBAT_UNTIL, 0L) > player.level().getGameTime();
	}

	/** Ticks until the move can be used again, or 0 if it is ready. */
	public static int cooldownLeft(Player player, Move move) {
		long readyAt = player.getAttachedOrElse(COOLDOWNS, Map.of()).getOrDefault(move.id(), 0L);
		return (int) Math.clamp(readyAt - player.level().getGameTime(), 0, move.cooldownTicks(1));
	}

	public static void startCooldown(ServerPlayer player, Move move) {
		Map<String, Long> cooldowns = new HashMap<>(player.getAttachedOrElse(COOLDOWNS, Map.of()));
		cooldowns.put(move.id(), player.level().getGameTime() + move.cooldownTicks(moves(player).level(move.id())));
		player.setAttached(COOLDOWNS, Map.copyOf(cooldowns));
	}
}

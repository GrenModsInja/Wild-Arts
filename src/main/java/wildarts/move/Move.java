package wildarts.move;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import wildarts.ServerSettings;

/** One move. It only knows what it does, not whether a key, item or command started it. */
public abstract class Move {
	/** Players see levels as stars. 2 and 4 shorten the cooldown, 3 adds strength, and 5 adds something special. */
	public static final int MAX_LEVEL = 5;

	private final String id;
	private final int cooldownTicks;
	private final int color;

	protected Move(String id, int cooldownTicks, int color) {
		this.id = id;
		this.cooldownTicks = cooldownTicks;
		this.color = color;
	}

	/**
	 * Runs on the server. Returns false if the move could not be used, so no cooldown starts.
	 * The move level goes from 1 to {@link #MAX_LEVEL}.
	 */
	public abstract boolean perform(ServerLevel level, ServerPlayer player, int moveLevel);

	/** Damage of one hit before the server's settings, or 0 for moves that don't hurt anything. Goes up at level 3. */
	protected abstract float normalDamage(int moveLevel);

	/** Damage of one hit on this server. */
	public final float damage(int moveLevel) {
		return onThisServer(normalDamage(moveLevel));
	}

	/** Whether it does damage by itself, without a combo. */
	public final boolean hurts() {
		return normalDamage(1) > 0;
	}

	/** Whether this server lets players use, learn and find it. */
	public final boolean enabled() {
		return ServerSettings.move(id).enabled();
	}

	/** Damage after the server's setting for this move. */
	protected final float onThisServer(float damage) {
		return damage * ServerSettings.move(id).damage();
	}

	/** How often its lucky effect happens, in percent, or 0 if it has none. */
	public int chance() {
		return 0;
	}

	/** Rolls for the lucky effect. Tests can set wildarts.testChance to 0 or 100 to know what will happen. */
	public final boolean isLucky(ServerLevel level) {
		return level.getRandom().nextInt(100) < Integer.getInteger("wildarts.testChance", chance());
	}

	/** Explains the lucky effect. Only for moves with a {@link #chance}. */
	public Component chanceText() {
		return Component.translatable("move.wildarts." + id + ".chance", chance());
	}

	public String id() {
		return id;
	}

	/** 20 ticks are one second. */
	public int cooldownTicks(int moveLevel) {
		int percent = moveLevel >= 4 ? 70 : moveLevel >= 2 ? 85 : 100;
		return Math.max(1, Math.round(cooldownTicks * percent / 100 * ServerSettings.move(id).cooldown()));
	}

	public int color() {
		return color;
	}

	public Component displayName() {
		return Component.translatable("move.wildarts." + id);
	}

	/** A number as text, with at most one decimal, and none for whole numbers. */
	public static String number(float value) {
		float rounded = Math.round(value * 10) / 10F;
		return rounded == (int) rounded ? Integer.toString((int) rounded) : Float.toString(rounded);
	}

	/** A level as text, such as three filled stars and two empty ones. */
	public static String stars(int moveLevel) {
		return "\u2605".repeat(moveLevel) + "\u2606".repeat(MAX_LEVEL - moveLevel);
	}

	/** What reaching a level improves. */
	public Component bonus(int moveLevel) {
		return Component.translatable(moveLevel % 2 == 0
			? "screen.wildarts.faster" : "move.wildarts." + id + ".level" + moveLevel);
	}

	/** The mobs it does more damage to, in words. */
	public Component goodAgainst() {
		return Component.translatable("move.wildarts." + id + ".strong");
	}

	/** The mobs it does less damage to, in words. */
	public Component badAgainst() {
		return Component.translatable("move.wildarts." + id + ".resisted");
	}

	public Component description() {
		return Component.translatable("move.wildarts." + id + ".description");
	}
}

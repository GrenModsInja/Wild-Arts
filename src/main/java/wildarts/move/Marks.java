package wildarts.move;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.LivingEntity;
import wildarts.WildArts;

/** Remembers which targets are soaked, frosted or held. Every nearby player's game knows too, so it can show hints. */
public final class Marks {
	public static final int SOAK_TICKS = 120;

	/** The game time when each mark wears off. */
	private static final AttachmentType<Long> SOAKED_UNTIL = mark("soaked_until");
	private static final AttachmentType<Long> FROSTED_UNTIL = mark("frosted_until");

	/** While this lasts, players see the target inside a block of ice. */
	private static final AttachmentType<Long> FROZEN_UNTIL = mark("frozen_until");

	/** While this lasts, players see vines around the target. */
	private static final AttachmentType<Long> SNARED_UNTIL = mark("snared_until");

	/** Players who were just frozen can't be frozen again until this time, so nobody can be held still for a whole fight. */
	private static final AttachmentType<Long> FREEZE_PROOF_UNTIL = mark("freeze_proof_until");
	private static final AttachmentType<Long> PARALYSIS_PROOF_UNTIL = mark("paralysis_proof_until");
	private static final AttachmentType<Long> SNARE_PROOF_UNTIL = mark("snare_proof_until");
	/** Freezing, paralysis and vines hold a player for one second, so this leaves at least five seconds before the next. */
	private static final int PROOF_TICKS = 120;

	private Marks() {
	}

	/** Loads this class, which creates the marks above. */
	public static void register() {
	}

	private static AttachmentType<Long> mark(String name) {
		return AttachmentRegistry.create(WildArts.id(name),
			builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	}

	static void soak(LivingEntity target) {
		target.setAttached(SOAKED_UNTIL, target.level().getGameTime() + SOAK_TICKS);
	}

	static void frost(LivingEntity target, int ticks) {
		target.setAttached(FROSTED_UNTIL, target.level().getGameTime() + ticks);
	}

	static void encase(LivingEntity target, int ticks) {
		target.setAttached(FROZEN_UNTIL, target.level().getGameTime() + ticks);
	}

	static void entangle(LivingEntity target, int ticks) {
		target.setAttached(SNARED_UNTIL, target.level().getGameTime() + ticks);
	}

	static void makeFreezeProof(LivingEntity target) {
		target.setAttached(FREEZE_PROOF_UNTIL, target.level().getGameTime() + PROOF_TICKS);
	}

	static void makeParalysisProof(LivingEntity target) {
		target.setAttached(PARALYSIS_PROOF_UNTIL, target.level().getGameTime() + PROOF_TICKS);
	}

	static void makeSnareProof(LivingEntity target) {
		target.setAttached(SNARE_PROOF_UNTIL, target.level().getGameTime() + PROOF_TICKS);
	}

	/** Not a player who was frozen, paralyzed or snared a moment ago. */
	static boolean canParalyze(LivingEntity target) {
		return isOver(target, PARALYSIS_PROOF_UNTIL) && isOver(target, FREEZE_PROOF_UNTIL) && isOver(target, SNARE_PROOF_UNTIL);
	}

	/** The same limit as paralysis, so the two can't take turns. */
	static boolean canSnare(LivingEntity target) {
		return canParalyze(target);
	}

	private static boolean isOver(LivingEntity target, AttachmentType<Long> mark) {
		return target.getAttachedOrElse(mark, 0L) <= target.level().getGameTime();
	}

	public static boolean isSoaked(LivingEntity target) {
		return target.getAttachedOrElse(SOAKED_UNTIL, 0L) > target.level().getGameTime();
	}

	/** Water and rain count as well. */
	public static boolean isWet(LivingEntity target) {
		return isSoaked(target) || target.isInWaterOrRain();
	}

	/** Wet, and not a player who was frozen a moment ago. */
	public static boolean canFreeze(LivingEntity target) {
		return isWet(target) && isOver(target, FREEZE_PROOF_UNTIL);
	}

	public static boolean isFrozen(LivingEntity target) {
		return !isOver(target, FROZEN_UNTIL);
	}

	static int frozenTicksLeft(LivingEntity target) {
		return ticksLeft(target, FROZEN_UNTIL);
	}

	static int snaredTicksLeft(LivingEntity target) {
		return ticksLeft(target, SNARED_UNTIL);
	}

	private static int ticksLeft(LivingEntity target, AttachmentType<Long> mark) {
		return (int) Math.max(0, target.getAttachedOrElse(mark, 0L) - target.level().getGameTime());
	}

	public static boolean isSnared(LivingEntity target) {
		return !isOver(target, SNARED_UNTIL);
	}

	public static boolean isFrosted(LivingEntity target) {
		return target.getAttachedOrElse(FROSTED_UNTIL, 0L) > target.level().getGameTime();
	}
}

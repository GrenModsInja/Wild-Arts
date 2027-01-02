package wildarts.move;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Set;
import wildarts.MoveEffect;
import wildarts.MoveSound;

/** Puts the player behind the target they look at, and strikes it. Level 5 also hides the player for a moment. */
public class ShadowStepMove extends Move {
	private static final double RANGE = 12;
	/** Between the target and the player. */
	private static final double GAP = 0.6;
	private static final int HIDDEN_TICKS = 60;
	/** Straight behind is best. If something is in the way, more and more to the side. */
	private static final int[] TURNS = {0, 30, -30, 60, -60, 90, -90};
	/** The same height is best, but the ground may go up or down. */
	private static final int[] HEIGHTS = {0, 1, -1, -2};

	public ShadowStepMove() {
		super("shadow_step", 140, 0x9A4DF0);
	}

	@Override
	protected float normalDamage(int moveLevel) {
		return moveLevel >= 3 ? 6 : 5;
	}

	@Override
	public boolean perform(ServerLevel level, ServerPlayer player, int moveLevel) {
		if (player.isPassenger()) {
			return false;
		}
		HitResult hit = ProjectileUtil.getHitResultOnViewVector(player,
			entity -> entity instanceof LivingEntity target && Targets.canHit(player, target), RANGE);
		if (!(hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target)) {
			player.displayClientMessage(Component.translatable("message.wildarts.no_target"), true);
			return false;
		}
		Vec3 from = player.position();
		Vec3 to = behind(level, player, target);
		if (to == null) {
			player.displayClientMessage(Component.translatable("message.wildarts.no_room"), true);
			return false;
		}
		Vec3 look = target.getBoundingBox().getCenter().subtract(to.add(0, player.getEyeHeight(Pose.STANDING), 0));
		float turn = (float) Math.toDegrees(Mth.atan2(-look.x, look.z));
		float down = (float) -Math.toDegrees(Mth.atan2(look.y, look.horizontalDistance()));
		if (!player.teleportTo(level, to.x, to.y, to.z, Set.of(), turn, down)) {
			return false;
		}
		player.resetFallDistance();
		MoveEffect.line(level, MoveEffect.Kind.SHADOW, from, to);
		MoveSound.SHADOW_STEP.play(level, to);
		Hits.hurt(level, player, target, this, damage(moveLevel), level.damageSources().playerAttack(player));
		if (moveLevel >= MAX_LEVEL) {
			player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, HIDDEN_TICKS, 0, false, false, true));
		}
		return true;
	}

	/** A safe place behind the target, or null if there is none. */
	private static Vec3 behind(ServerLevel level, ServerPlayer player, LivingEntity target) {
		// Mobs turn their heads to look at the player, so their bodies show better where their backs are.
		float facing = target instanceof Player ? target.getYRot() : target.yBodyRot;
		double distance = (target.getBbWidth() + player.getBbWidth()) / 2 + GAP;
		for (int turn : TURNS) {
			Vec3 spot = target.position().subtract(Vec3.directionFromRotation(0, facing + turn).scale(distance));
			for (int height : HEIGHTS) {
				Vec3 at = spot.add(0, height, 0);
				if (isSafe(level, player, target, at)) {
					return at;
				}
			}
		}
		return null;
	}

	/** Room to stand, something to stand on or swim in, nothing that burns, and no wall between there and the target. */
	private static boolean isSafe(ServerLevel level, ServerPlayer player, LivingEntity target, Vec3 at) {
		AABB body = player.getDimensions(Pose.STANDING).makeBoundingBox(at);
		if (!level.getWorldBorder().isWithinBounds(body) || !level.noCollision(player, body)) {
			return false;
		}
		AABB withGround = body.expandTowards(0, -1, 0);
		if (level.getBlockStates(withGround).anyMatch(state -> state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE))) {
			return false;
		}
		boolean canStay = !level.noCollision(player, withGround)
			|| level.getBlockStates(body).anyMatch(state -> state.getFluidState().is(FluidTags.WATER));
		return canStay && level.clip(new ClipContext(target.getEyePosition(), body.getCenter(),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}
}

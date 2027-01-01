package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import wildarts.MoveEffect;
import wildarts.client.ClientSettings;
import wildarts.client.ClientSettings.Effects;
import wildarts.move.Cinder;
import wildarts.move.Moves;
import wildarts.move.RimeShard;
import wildarts.move.TideStar;

/** Shows the effects the server sends, and the trails behind flying shots. */
public final class MoveEffects {
	private static final int QUAKE_TICKS = 9;
	private static final int ICE_TICKS = 8;
	private static final double TRAIL_FROM = 3;

	private static final List<Shape> SHAPES = new ArrayList<>();
	private static final GroundCracks CRACKS = new GroundCracks();
	private static final Casing ICE = Casing.ice();
	private static final Casing VINES = Casing.vines();
	private static ClientLevel level;

	private MoveEffects() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(MoveEffect.TYPE, (effect, context) -> show(effect));
		ClientTickEvents.END_CLIENT_TICK.register(MoveEffects::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(MoveEffects::draw);
	}

	private static void show(MoveEffect effect) {
		if (level == null || Minecraft.getInstance().level != level) {
			return;
		}
		switch (effect.kind()) {
			case QUAKE -> quake(effect.from(), effect.size());
			case BOLT -> bolt(effect.from(), effect.to());
			case DASH -> dash(effect.entity());
			case SPLASH -> splash(effect.from());
			case EMBERS -> embers(effect.from());
			case ICE -> ice(effect.from(), effect.size());
			case VINES -> vines(effect.from(), effect.to());
			case SHADOW -> shadow(effect.from(), effect.to());
		}
	}

	private static void tick(Minecraft minecraft) {
		if (minecraft.level != level) {
			level = minecraft.level;
			SHAPES.clear();
			CRACKS.forget();
			ICE.forget();
			VINES.forget();
			ScreenShake.stop();
		}
		if (level == null || minecraft.isPaused()) {
			return;
		}
		SHAPES.removeIf(Shape::tick);
		for (Shape shape : SHAPES) {
			if (shape instanceof WindTrail trail && trail.isFollowing()) {
				Vec3 feet = trail.entity().position().add(0, 0.2, 0);
				scatter(ParticleTypes.CLOUD, feet, 2, 0.3, 0.02);
			}
		}
		CRACKS.tick(level);
		ICE.tick(level);
		VINES.tick(level);
		ScreenShake.tick();
		for (Entity entity : level.entitiesForRendering()) {
			switch (entity) {
				case TideStar star -> {
					trail(star, new DustParticleOptions(0x4FB8FF, 0.7F), 3);
					trail(star, ParticleTypes.FALLING_WATER, 1);
				}
				case Cinder cinder -> {
					trail(cinder, ParticleTypes.FLAME, 3);
					trail(cinder, ParticleTypes.SMOKE, 1);
				}
				case RimeShard shard -> {
					trail(shard, ParticleTypes.SNOWFLAKE, 2);
					trail(shard, new DustParticleOptions(0xBFEFFF, 0.6F), 2);
				}
				default -> {
				}
			}
		}
	}

	private static void draw(LevelSubmitContext context) {
		if (level == null || SHAPES.isEmpty() && ICE.count() == 0 && VINES.count() == 0) {
			return;
		}
		PoseStack pose = context.poseStack();
		Vec3 camera = context.levelState().cameraRenderState.pos;
		float partialTicks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		for (Shape shape : SHAPES) {
			pose.pushPose();
			pose.translate(shape.origin.subtract(camera));
			shape.draw(pose, context.submitNodeCollector(), partialTicks);
			pose.popPose();
		}
		ICE.draw(pose, context.submitNodeCollector(), camera, partialTicks);
		VINES.draw(pose, context.submitNodeCollector(), camera, partialTicks);
	}

	// One method for each kind of effect.

	private static void quake(Vec3 at, double radius) {
		SHAPES.add(new Shockwave(level, at, radius, 0xE8B878, QUAKE_TICKS));
		ScreenShake.start(at);
		CRACKS.add(level, at, radius, some(45));
		// Bits of whatever the ground is made of, thrown up and out.
		RandomSource random = level.getRandom();
		int pieces = some(160);
		for (int i = 0; i < pieces; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double distance = Math.sqrt(random.nextDouble()) * radius;
			Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
			Vec3 spot = at.add(way.scale(distance));
			BlockPos ground = Ground.block(level, spot.x, spot.y, spot.z);
			if (ground != null) {
				level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(ground)),
					spot.x, Ground.top(level, ground) + 0.1, spot.z, way.x * 0.15, 0.25 + random.nextDouble() * 0.35, way.z * 0.15);
			}
		}
		int dust = some(24);
		for (int i = 0; i < dust; i++) {
			double angle = i * Math.PI * 2 / dust;
			level.addParticle(ParticleTypes.POOF, at.x + Math.cos(angle), at.y + 0.15, at.z + Math.sin(angle),
				Math.cos(angle) * radius * 0.07, 0.02, Math.sin(angle) * radius * 0.07);
		}
	}

	private static void bolt(Vec3 from, Vec3 to) {
		int branches = switch (ClientSettings.effects()) {
			case FULL -> 5;
			case REDUCED -> 2;
			case MINIMAL -> 0;
		};
		SHAPES.add(new Lightning(from, to, Moves.ARC_BOLT.color(), branches));
		scatter(ParticleTypes.ELECTRIC_SPARK, to, 26, 0.25, 0.5);
		scatter(ParticleTypes.END_ROD, to, 5, 0.1, 0.12);
	}

	private static void dash(int id) {
		Entity entity = level.getEntity(id);
		if (entity != null) {
			int ribbons = ClientSettings.effects() == Effects.FULL ? 5 : 2;
			SHAPES.add(new WindTrail(entity, 0xE2FFF8, ribbons));
			scatter(ParticleTypes.CLOUD, entity.position().add(0, 0.4, 0), 18, 0.3, 0.1);
			scatter(ParticleTypes.SMALL_GUST, entity.position().add(0, 0.6, 0), 2, 0.3, 0);
		}
	}

	private static void splash(Vec3 at) {
		burst(ParticleTypes.SPLASH, at, 24, 0.3);
		burst(ParticleTypes.FALLING_WATER, at, 10, 0);
		scatter(new DustParticleOptions(0x4FB8FF, 1.1F), at, 12, 0.35, 0);
		scatter(ParticleTypes.BUBBLE_POP, at, 6, 0.3, 0.05);
	}

	private static void embers(Vec3 at) {
		burst(ParticleTypes.FLAME, at, 26, 0.13);
		burst(ParticleTypes.SMALL_FLAME, at, 14, 0.2);
		scatter(ParticleTypes.LAVA, at, 5, 0.1, 0);
		scatter(ParticleTypes.LARGE_SMOKE, at, 6, 0.25, 0.03);
	}

	private static void ice(Vec3 at, double radius) {
		SHAPES.add(new Shockwave(level, at, radius, 0xC8F4FF, ICE_TICKS));
		burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), at, 40, 0.35);
		burst(ParticleTypes.SNOWFLAKE, at, 50, radius * 0.06);
		scatter(new DustParticleOptions(0xD8F8FF, 1.2F), at, 14, radius * 0.4, 0);
	}

	private static void vines(Vec3 from, Vec3 to) {
		int strands = switch (ClientSettings.effects()) {
			case FULL -> 4;
			case REDUCED -> 2;
			case MINIMAL -> 1;
		};
		SHAPES.add(new CreepingVines(level, from, to, strands));
		BlockParticleOption moss = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState());
		// Starts a little ahead, so it does not cover the player's view.
		for (double ahead = 1.5; ahead < from.distanceTo(to); ahead++) {
			scatter(moss, from.lerp(to, ahead / from.distanceTo(to)).add(0, 0.2, 0), 4, 0.2, 0.02);
		}
		burst(moss, to.add(0, 0.3, 0), 30, 0.2);
	}

	private static void shadow(Vec3 from, Vec3 to) {
		int streaks = switch (ClientSettings.effects()) {
			case FULL -> 9;
			case REDUCED -> 5;
			case MINIMAL -> 3;
		};
		SHAPES.add(new ShadowStreak(from, to, streaks, level.getRandom()));
		Vec3 middle = from.add(0, 0.9, 0);
		scatter(new DustParticleOptions(0x4A1787, 1.6F), middle, 30, 0.35, 0);
		scatter(ParticleTypes.LARGE_SMOKE, middle, 14, 0.3, 0.02);
		scatter(ParticleTypes.REVERSE_PORTAL, middle, 30, 0.3, 0.08);
		// The player who comes out there would see nothing else.
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.options.getCameraType().isFirstPerson() && minecraft.player.position().distanceTo(to) < 2) {
			return;
		}
		scatter(ParticleTypes.REVERSE_PORTAL, to.add(0, 0.2, 0), 20, 0.3, 0.05);
		scatter(new DustParticleOptions(0x4A1787, 1.2F), to.add(0, 0.2, 0), 12, 0.35, 0);
	}

	// Particles

	/** Fewer when the player wants less, but never none unless they asked for that. */
	private static int some(int count) {
		return (int) Math.ceil(count * ClientSettings.effects().particles);
	}

	/** Particles in a loose ball, drifting a little. */
	private static void scatter(ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
		RandomSource random = level.getRandom();
		for (int i = some(count); i > 0; i--) {
			level.addParticle(particle, at.x + random.nextGaussian() * spread, at.y + random.nextGaussian() * spread,
				at.z + random.nextGaussian() * spread, random.nextGaussian() * speed, random.nextGaussian() * speed, random.nextGaussian() * speed);
		}
	}

	/** Particles that fly out from one point in every direction. */
	private static void burst(ParticleOptions particle, Vec3 at, int count, double speed) {
		RandomSource random = level.getRandom();
		for (int i = some(count); i > 0; i--) {
			Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
			Vec3 start = at.add(way.scale(0.15));
			level.addParticle(particle, start.x, start.y, start.z, way.x * speed, way.y * speed + speed * 0.3, way.z * speed);
		}
	}

	/** Fills the gap since the last tick, since shots move two blocks at a time. Leaves out what would cover the player's view. */
	private static void trail(Entity shot, ParticleOptions particle, int count) {
		Vec3 before = new Vec3(shot.xo, shot.yo + 0.15, shot.zo);
		Vec3 now = shot.position().add(0, 0.15, 0);
		Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
		int steps = some(count);
		for (int i = 0; i < steps; i++) {
			Vec3 at = before.lerp(now, i / (double) steps);
			if (at.distanceTo(camera) > TRAIL_FROM) {
				level.addParticle(particle, at.x, at.y, at.z, 0, 0, 0);
			}
		}
	}

	// For the tests.

	public static int shapes() {
		return SHAPES.size();
	}

	public static int cracks() {
		return CRACKS.count();
	}

	public static int iceBlocks() {
		return ICE.count();
	}

	public static int vineWraps() {
		return VINES.count();
	}
}

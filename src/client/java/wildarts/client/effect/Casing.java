package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import wildarts.client.ClientSettings;
import wildarts.move.Marks;

/** Draws a block around targets that are held in place, and breaks it when they get out. */
final class Casing {
	private final Predicate<LivingEntity> isHeld;
	private final Block block;
	private final Identifier texture;
	private final int tint;
	/** How much of the target it covers, where 1 is all of it. */
	private final float cover;
	private List<LivingEntity> held = List.of();

	private Casing(Predicate<LivingEntity> isHeld, Block block, String texture, int tint, float cover) {
		this.isHeld = isHeld;
		this.block = block;
		this.texture = Identifier.withDefaultNamespace("textures/block/" + texture + ".png");
		this.tint = tint;
		this.cover = cover;
	}

	/** Around frozen targets. */
	static Casing ice() {
		return new Casing(Marks::isFrozen, Blocks.ICE, "ice", 0xFFFFFFFF, 1);
	}

	/** Around snared targets, up to the shoulders. Minecraft's vine picture is gray, so it needs a color. */
	static Casing vines() {
		return new Casing(Marks::isSnared, Blocks.VINE, "vine", 0xFF6FB03C, 0.75F);
	}

	void tick(ClientLevel level) {
		List<LivingEntity> now = new ArrayList<>();
		for (Entity entity : level.entitiesForRendering()) {
			if (entity instanceof LivingEntity living && living.isAlive() && isHeld.test(living)) {
				now.add(living);
			}
		}
		for (LivingEntity before : held) {
			if (!now.contains(before)) {
				breakApart(level, before);
			}
		}
		held = now;
	}

	private void breakApart(ClientLevel level, LivingEntity target) {
		int pieces = Math.round(30 * ClientSettings.effects().particles);
		for (int i = 0; i < pieces; i++) {
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block.defaultBlockState()),
				target.getRandomX(0.6), target.getRandomY(), target.getRandomZ(0.6), 0, 0.1, 0);
		}
	}

	int count() {
		return held.size();
	}

	void forget() {
		held = List.of();
	}

	void draw(PoseStack pose, SubmitNodeCollector collector, Vec3 camera, float partialTicks) {
		Minecraft minecraft = Minecraft.getInstance();
		for (LivingEntity target : held) {
			// Players would only see the inside of their own ice or vines.
			if (target == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) {
				continue;
			}
			int light = LightCoordsUtil.getLightCoords(target.level(), target.blockPosition().above());
			float width = target.getBbWidth() * 1.15F + 0.15F;
			float height = (target.getBbHeight() * 1.05F + 0.1F) * cover;
			Vec3 at = target.getPosition(partialTicks).subtract(camera);
			pose.pushPose();
			pose.translate(at.x - width / 2, at.y + 0.01, at.z - width / 2);
			collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(texture), (last, buffer) -> box(last, buffer, width, height, light));
			pose.popPose();
		}
	}

	private void box(PoseStack.Pose pose, VertexConsumer buffer, float width, float height, int light) {
		Vec3 x = new Vec3(width, 0, 0);
		Vec3 y = new Vec3(0, height, 0);
		Vec3 z = new Vec3(0, 0, width);
		side(pose, buffer, Vec3.ZERO, x, y, light);
		side(pose, buffer, z, x, y, light);
		side(pose, buffer, Vec3.ZERO, z, y, light);
		side(pose, buffer, x, z, y, light);
		if (cover == 1) {
			side(pose, buffer, y, x, z, light);
		}
	}

	/** Covers one side with whole blocks, cutting off the last ones, so the picture is never stretched. */
	private void side(PoseStack.Pose pose, VertexConsumer buffer, Vec3 corner, Vec3 across, Vec3 along, int light) {
		double wide = across.length();
		double tall = along.length();
		Vec3 normal = across.cross(along).normalize();
		for (int i = 0; i < wide; i++) {
			for (int j = 0; j < tall; j++) {
				float u = (float) Math.min(1, wide - i);
				float v = (float) Math.min(1, tall - j);
				Vec3 a = corner.add(across.scale(i / wide)).add(along.scale(j / tall));
				Vec3 right = across.scale(u / wide);
				Vec3 up = along.scale(v / tall);
				corner(pose, buffer, a, 0, 1, normal, light);
				corner(pose, buffer, a.add(right), u, 1, normal, light);
				corner(pose, buffer, a.add(right).add(up), u, 1 - v, normal, light);
				corner(pose, buffer, a.add(up), 0, 1 - v, normal, light);
			}
		}
	}

	private void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, Vec3 normal, int light) {
		buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(tint).setUv(u, v)
			.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
			.setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
	}
}

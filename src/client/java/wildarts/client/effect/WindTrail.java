package wildarts.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Ribbons of wind that twist behind a dashing player, then fade. */
final class WindTrail extends Shape {
	private static final int FOLLOW_TICKS = 12;
	private static final int FADE_TICKS = 9;
	private static final double TWIST = 0.55;

	private record Point(Vec3 at, Vec3 side, Vec3 up, int age) {
	}

	private final Entity entity;
	private final int color;
	private final int ribbons;
	private final List<Point> points = new ArrayList<>();

	WindTrail(Entity entity, int color, int ribbons) {
		super(entity.position(), FOLLOW_TICKS + FADE_TICKS);
		this.entity = entity;
		this.color = color;
		this.ribbons = ribbons;
	}

	boolean isFollowing() {
		return age < FOLLOW_TICKS && !entity.isRemoved();
	}

	Entity entity() {
		return entity;
	}

	@Override
	boolean tick() {
		Vec3 middle = entity.position().add(0, entity.getBbHeight() * 0.5, 0).subtract(origin);
		Vec3 moved = points.isEmpty() ? entity.getDeltaMovement() : middle.subtract(points.getLast().at());
		if (isFollowing() && moved.lengthSqr() > 0.01) {
			Vec3 way = moved.normalize();
			Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
			points.add(new Point(middle, side, side.cross(way), age));
		}
		return super.tick();
	}

	@Override
	void draw(PoseStack pose, SubmitNodeCollector collector, float partialTicks) {
		List<Point> now = List.copyOf(points);
		float time = age + partialTicks;
		collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (last, buffer) -> {
			for (int ribbon = 0; ribbon < ribbons; ribbon++) {
				for (int i = 1; i < now.size(); i++) {
					Vec3 a = on(now.get(i - 1), i - 1, ribbon);
					Vec3 b = on(now.get(i), i, ribbon);
					Vec3 tall = now.get(i).up().scale(0.05);
					quad(last, buffer, a.subtract(tall), a.add(tall), b.add(tall), b.subtract(tall),
						fade(now.get(i - 1), time), fade(now.get(i), time));
				}
			}
		});
	}

	private Vec3 on(Point point, int number, int ribbon) {
		double angle = number * TWIST + ribbon * Math.PI * 2 / ribbons;
		return point.at().add(point.side().scale(Math.cos(angle) * 0.55)).add(point.up().scale(Math.sin(angle) * 0.7));
	}

	private int fade(Point point, float time) {
		return ARGB.color((int) (200 * clearView(origin.add(point.at())) * Math.clamp(1 - (time - point.age()) / FADE_TICKS, 0, 1)), color);
	}
}

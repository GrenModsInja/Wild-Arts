package wildarts;

import java.util.stream.IntStream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The sounds of the moves, and of opening a scroll. Each one is two sounds played together. They are listed in sounds.json, which mixes
 * Minecraft's own sounds, so a resource pack can replace them.
 */
public enum MoveSound {
	TIDE_THROW, TIDE_SPLASH, GALE_DASH, QUAKE_STOMP, CINDER_SHOOT, CINDER_HIT, RIME_THROW, RIME_SHATTER, FREEZE, ARC_BOLT, VINE_SNARE, SHADOW_STEP, SCROLL_OPEN;

	private static final int LAYERS = 2;

	private final SoundEvent[] layers = IntStream.rangeClosed(1, LAYERS).mapToObj(this::layer).toArray(SoundEvent[]::new);

	private SoundEvent layer(int number) {
		var id = WildArts.id("move." + name().toLowerCase(java.util.Locale.ROOT) + "_" + number);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Loads this class, which registers the sounds. */
	public static void register() {
	}

	/** Everyone nearby hears it. */
	public void play(Level level, Vec3 at) {
		float pitch = 0.95F + level.getRandom().nextFloat() * 0.1F;
		for (SoundEvent layer : layers) {
			level.playSound(null, at.x, at.y, at.z, layer, SoundSource.PLAYERS, 1, pitch);
		}
	}
}

package wildarts.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wildarts.WildArts;

/** What this player wants to see. Kept in config/wildarts-client.json, and changed in the Effects screen. */
public final class ClientSettings {
	private static final Logger LOGGER = LoggerFactory.getLogger(WildArts.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public enum Effects {
		FULL(1), REDUCED(0.35F), MINIMAL(0);

		/** How many of the particles to show, from 0 to 1. */
		public final float particles;

		Effects(float particles) {
			this.particles = particles;
		}

		Effects next() {
			return values()[(ordinal() + 1) % values().length];
		}
	}

	/** The shape of the file. */
	private static final class ConfigFile {
		private Effects effects = Effects.FULL;
		private boolean screenShake = true;
	}

	private static ConfigFile current = new ConfigFile();

	private ClientSettings() {
	}

	/** A missing or broken file means the normal settings. */
	public static void load() {
		current = new ConfigFile();
		if (!Files.exists(path())) {
			return;
		}
		try {
			ConfigFile file = GSON.fromJson(Files.readString(path()), ConfigFile.class);
			if (file != null) {
				current = file;
			}
		} catch (IOException | JsonParseException problem) {
			LOGGER.warn("Using the normal effect settings, because {} could not be used: {}", path(), problem.getMessage());
		}
		if (current.effects == null) {
			current.effects = Effects.FULL;
		}
	}

	private static void save() {
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(current) + "\n");
		} catch (IOException problem) {
			LOGGER.warn("Could not save the effect settings to {}: {}", path(), problem.getMessage());
		}
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(WildArts.MOD_ID + "-client.json");
	}

	public static Effects effects() {
		return current.effects;
	}

	public static boolean screenShake() {
		return current.screenShake;
	}

	public static void setEffects(Effects effects) {
		current.effects = effects;
		save();
	}

	public static void setScreenShake(boolean screenShake) {
		current.screenShake = screenShake;
		save();
	}
}

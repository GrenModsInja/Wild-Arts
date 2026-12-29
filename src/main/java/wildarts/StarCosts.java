package wildarts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wildarts.move.Move;

/**
 * How many extra scrolls each star takes. Set in config/wildarts.json, so modpacks can change it.
 * A server's costs win: they are sent to each player who joins, and used until that player leaves.
 */
public final class StarCosts {
	public static final List<Integer> DEFAULT = List.of(2, 4, 8, 16);
	private static final int HIGHEST = 10_000;
	private static final Logger LOGGER = LoggerFactory.getLogger(WildArts.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** The shape of the file. */
	private static final class ConfigFile {
		private List<Integer> scrollsPerStar = DEFAULT;
	}

	private static List<Integer> fromFile = DEFAULT;
	/** Read by both the game and its built-in server, which run on different threads. */
	private static volatile List<Integer> current = DEFAULT;

	private StarCosts() {
	}

	/** Reads the file, or makes it the first time. A broken file is left alone, and the normal costs are used. */
	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(WildArts.MOD_ID + ".json");
		try {
			if (Files.exists(path)) {
				fromFile = parse(Files.readString(path));
			} else {
				Files.createDirectories(path.getParent());
				Files.writeString(path, GSON.toJson(new ConfigFile()) + "\n");
			}
		} catch (IOException | JsonParseException | IllegalArgumentException problem) {
			LOGGER.warn("Using the normal star costs, because {} could not be used: {}", path, problem.getMessage());
		}
		current = fromFile;
	}

	public static List<Integer> parse(String json) {
		ConfigFile file = GSON.fromJson(json, ConfigFile.class);
		if (file == null || !valid(file.scrollsPerStar)) {
			throw new IllegalArgumentException("scrollsPerStar needs " + (Move.MAX_LEVEL - 1)
				+ " whole numbers from 1 to " + HIGHEST);
		}
		return List.copyOf(file.scrollsPerStar);
	}

	private static boolean valid(List<Integer> costs) {
		return costs != null && costs.size() == Move.MAX_LEVEL - 1
			&& costs.stream().allMatch(cost -> cost != null && cost >= 1 && cost <= HIGHEST);
	}

	public static List<Integer> current() {
		return current;
	}

	/** Uses the costs of the server this player joined. */
	public static void useFromServer(List<Integer> costs) {
		if (valid(costs)) {
			current = List.copyOf(costs);
		}
	}

	/** Goes back to this game's own file. */
	public static void reset() {
		current = fromFile;
	}

	/** How many extra scrolls it takes to go from this level to the next one. */
	public static int toLevelUp(int level) {
		return current.get(level - 1);
	}
}

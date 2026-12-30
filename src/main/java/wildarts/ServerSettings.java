package wildarts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.netty.buffer.ByteBuf;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wildarts.move.Move;
import wildarts.move.Moves;

/**
 * What server owners and modpacks can change, in config/wildarts.json.
 * A server's settings win: they are sent to each player who joins, and used until that player leaves.
 *
 * @param scrollsPerStar how many extra scrolls each star takes
 * @param scrollDropRate multiplies the chance to find a scroll in chests and from mobs, so 1 changes nothing and 0 means never
 * @param moves the settings of each move, by ID
 */
public record ServerSettings(List<Integer> scrollsPerStar, float scrollDropRate, Map<String, MoveSettings> moves) {
	/** A move that is turned off can't be used, learned, crafted or found. Both numbers multiply the normal value, so 1 changes nothing. */
	public record MoveSettings(boolean enabled, float damage, float cooldown) {
		public static final MoveSettings DEFAULT = new MoveSettings(true, 1, 1);
		static final StreamCodec<ByteBuf, MoveSettings> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, MoveSettings::enabled, ByteBufCodecs.FLOAT, MoveSettings::damage, ByteBufCodecs.FLOAT, MoveSettings::cooldown, MoveSettings::new);
	}

	/** Settings that were read, and what was wrong with the ones that could not be used. */
	public record Parsed(ServerSettings settings, List<String> problems) {
	}

	public static final ServerSettings DEFAULT = new ServerSettings(List.of(2, 4, 8, 16), 1, Map.of());
	public static final StreamCodec<ByteBuf, ServerSettings> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), ServerSettings::scrollsPerStar,
		ByteBufCodecs.FLOAT, ServerSettings::scrollDropRate,
		ByteBufCodecs.map(HashMap::new, ByteBufCodecs.stringUtf8(64), MoveSettings.CODEC), ServerSettings::moves, ServerSettings::new);

	private static final int MOST_SCROLLS = 10_000;
	private static final float LOWEST = 0.1F;
	private static final float HIGHEST = 100;
	private static final Logger LOGGER = LoggerFactory.getLogger(WildArts.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static ServerSettings fromFile = DEFAULT;
	/** Read by both the game and its built-in server, which run on different threads. */
	private static volatile ServerSettings current = DEFAULT;

	public ServerSettings {
		scrollsPerStar = List.copyOf(scrollsPerStar);
		moves = Map.copyOf(moves);
	}

	/** Reads the file, or makes it the first time. New settings are added to an older file, but one with mistakes is left alone. */
	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(WildArts.MOD_ID + ".json");
		try {
			String before = Files.exists(path) ? Files.readString(path) : "{}";
			Parsed parsed = parse(before);
			parsed.problems().forEach(problem -> LOGGER.warn("Using the normal value in {}: {}", path, problem));
			fromFile = parsed.settings();
			JsonObject complete = fromFile.toJson();
			if (parsed.problems().isEmpty() && isMissingSome(JsonParser.parseString(before).getAsJsonObject(), complete)) {
				Files.createDirectories(path.getParent());
				Files.writeString(path, GSON.toJson(complete) + "\n");
			}
		} catch (IOException problem) {
			LOGGER.warn("Could not read or write {}: {}", path, problem.getMessage());
		}
		current = fromFile;
	}

	private static boolean isMissingSome(JsonObject file, JsonObject complete) {
		return complete.entrySet().stream().anyMatch(setting -> !file.has(setting.getKey())
			|| setting.getValue().isJsonObject() && isMissingSome(file.getAsJsonObject(setting.getKey()), setting.getValue().getAsJsonObject()));
	}

	/** Anything missing or wrong gets its normal value, so one mistake does not undo the rest of the file. */
	public static Parsed parse(String json) {
		List<String> problems = new ArrayList<>();
		JsonObject file = new JsonObject();
		try {
			file = asObject(JsonParser.parseString(json), "the file", problems);
		} catch (JsonParseException broken) {
			problems.add("the file is not valid JSON: " + broken.getMessage());
		}
		warnAboutUnknown(file, Set.of("scrollsPerStar", "scrollDropRate", "moves"), "", problems);

		List<Integer> scrolls = DEFAULT.scrollsPerStar;
		if (file.has("scrollsPerStar")) {
			scrolls = readScrolls(file.get("scrollsPerStar"), problems);
		}
		float dropRate = readMultiplier(file, "", "scrollDropRate", 0, problems);
		Map<String, MoveSettings> moves = new HashMap<>();
		if (file.has("moves")) {
			JsonObject all = asObject(file.get("moves"), "moves", problems);
			for (String id : all.keySet()) {
				if (Moves.get(id) == null) {
					problems.add("there is no move called " + id);
					continue;
				}
				JsonObject move = asObject(all.get(id), id, problems);
				warnAboutUnknown(move, Set.of("enabled", "damage", "cooldown"), id + ".", problems);
				moves.put(id, new MoveSettings(readEnabled(move, id, problems),
					readMultiplier(move, id + ".", "damage", LOWEST, problems), readMultiplier(move, id + ".", "cooldown", LOWEST, problems)));
			}
		}
		return new Parsed(new ServerSettings(scrolls, dropRate, moves), List.copyOf(problems));
	}

	private static JsonObject asObject(JsonElement json, String name, List<String> problems) {
		if (json.isJsonObject()) {
			return json.getAsJsonObject();
		}
		problems.add(name + " needs to be in { }");
		return new JsonObject();
	}

	private static void warnAboutUnknown(JsonObject json, Set<String> known, String where, List<String> problems) {
		for (String key : json.keySet()) {
			if (!known.contains(key)) {
				problems.add("there is no setting called " + where + key);
			}
		}
	}

	private static List<Integer> readScrolls(JsonElement json, List<String> problems) {
		List<Integer> scrolls = new ArrayList<>();
		if (json.isJsonArray()) {
			for (JsonElement cost : json.getAsJsonArray()) {
				double number = number(cost);
				if (number == Math.rint(number)) {
					scrolls.add((int) number);
				}
			}
			if (scrolls.size() == json.getAsJsonArray().size() && validScrolls(scrolls)) {
				return scrolls;
			}
		}
		problems.add("scrollsPerStar needs " + (Move.MAX_LEVEL - 1) + " whole numbers from 1 to " + MOST_SCROLLS);
		return DEFAULT.scrollsPerStar;
	}

	private static boolean readEnabled(JsonObject move, String id, List<String> problems) {
		if (!move.has("enabled")) {
			return true;
		}
		if (move.get("enabled") instanceof JsonPrimitive value && value.isBoolean()) {
			return value.getAsBoolean();
		}
		problems.add(id + ".enabled needs to be true or false");
		return true;
	}

	private static float readMultiplier(JsonObject json, String where, String name, float lowest, List<String> problems) {
		if (!json.has(name)) {
			return 1;
		}
		float number = (float) number(json.get(name));
		if (validMultiplier(number, lowest)) {
			return number;
		}
		problems.add(where + name + " needs to be a number from " + (lowest == 0 ? "0" : lowest) + " to " + (int) HIGHEST);
		return 1;
	}

	/** The number, or NaN if it is something else. */
	private static double number(JsonElement json) {
		return json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber() ? json.getAsDouble() : Double.NaN;
	}

	private static boolean validScrolls(List<Integer> scrolls) {
		return scrolls.size() == Move.MAX_LEVEL - 1 && scrolls.stream().allMatch(cost -> cost >= 1 && cost <= MOST_SCROLLS);
	}

	private static boolean validMultiplier(float number, float lowest) {
		return number >= lowest && number <= HIGHEST;
	}

	private boolean valid() {
		return validScrolls(scrollsPerStar) && validMultiplier(scrollDropRate, 0) && moves.values().stream()
			.allMatch(move -> validMultiplier(move.damage, LOWEST) && validMultiplier(move.cooldown, LOWEST));
	}

	/** Every setting, including the ones that were not in the file. */
	private JsonObject toJson() {
		JsonObject all = new JsonObject();
		for (Move move : Moves.all()) {
			all.add(move.id(), GSON.toJsonTree(of(move.id())));
		}
		JsonObject file = new JsonObject();
		file.add("scrollsPerStar", GSON.toJsonTree(scrollsPerStar));
		file.addProperty("scrollDropRate", scrollDropRate);
		file.add("moves", all);
		return file;
	}

	private MoveSettings of(String move) {
		return moves.getOrDefault(move, MoveSettings.DEFAULT);
	}

	public static ServerSettings current() {
		return current;
	}

	/** The settings of one move. */
	public static MoveSettings move(String id) {
		return current.of(id);
	}

	/** How many extra scrolls it takes to go from this level to the next one. */
	public static int toLevelUp(int level) {
		return current.scrollsPerStar.get(level - 1);
	}

	/** Uses the settings of the server this player joined. */
	public static void useFromServer(ServerSettings settings) {
		if (settings.valid()) {
			current = settings;
		}
	}

	/** Goes back to this game's own file. */
	public static void reset() {
		current = fromFile;
	}
}

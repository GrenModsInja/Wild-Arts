package wildarts;

import wildarts.move.Move;
import wildarts.move.Moves;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;

/** Where scrolls are found. Mobs drop the move that is most like how they fight. */
public final class ScrollLoot {
	/** Extra chance per level of the Looting enchantment, before the server's drop rate. */
	private static final float LOOTING_BONUS = 0.01F;

	/** A chance of 0.25 means one in four, before the server's drop rate. */
	public record Source(ResourceKey<LootTable> table, Move move, float chance, boolean fromMob) {
	}

	public static final List<Source> SOURCES = List.of(
		// Water places
		chest(BuiltInLootTables.SHIPWRECK_TREASURE, Moves.TIDE_SHURIKEN, 0.25F),
		chest(BuiltInLootTables.UNDERWATER_RUIN_BIG, Moves.TIDE_SHURIKEN, 0.20F),
		chest(BuiltInLootTables.BURIED_TREASURE, Moves.TIDE_SHURIKEN, 0.35F),
		mob(EntityTypes.DROWNED, Moves.TIDE_SHURIKEN, 0.03F), // throws tridents
		// Open places, and the breeze's home
		chest(BuiltInLootTables.DESERT_PYRAMID, Moves.GALE_DASH, 0.15F),
		chest(BuiltInLootTables.PILLAGER_OUTPOST, Moves.GALE_DASH, 0.25F),
		chest(BuiltInLootTables.TRIAL_CHAMBERS_CORRIDOR, Moves.GALE_DASH, 0.15F),
		mob(EntityTypes.PHANTOM, Moves.GALE_DASH, 0.05F), // swoops at players
		mob(EntityTypes.BREEZE, Moves.GALE_DASH, 0.10F), // leaps on the wind
		// Underground places
		chest(BuiltInLootTables.SIMPLE_DUNGEON, Moves.QUAKE_STOMP, 0.20F),
		chest(BuiltInLootTables.ABANDONED_MINESHAFT, Moves.QUAKE_STOMP, 0.15F),
		chest(BuiltInLootTables.STRONGHOLD_CORRIDOR, Moves.QUAKE_STOMP, 0.20F),
		mob(EntityTypes.CREEPER, Moves.QUAKE_STOMP, 0.03F), // blasts everything nearby
		mob(EntityTypes.RAVAGER, Moves.QUAKE_STOMP, 0.25F), // its roar hurts and pushes back
		// Nether places
		chest(BuiltInLootTables.NETHER_BRIDGE, Moves.CINDER_BURST, 0.20F),
		chest(BuiltInLootTables.RUINED_PORTAL, Moves.CINDER_BURST, 0.10F),
		mob(EntityTypes.BLAZE, Moves.CINDER_BURST, 0.05F), // fires three shots in a burst
		// Cold places
		chest(BuiltInLootTables.IGLOO_CHEST, Moves.RIME_SHARD, 0.35F),
		chest(BuiltInLootTables.ANCIENT_CITY_ICE_BOX, Moves.RIME_SHARD, 0.25F),
		chest(BuiltInLootTables.VILLAGE_SNOWY_HOUSE, Moves.RIME_SHARD, 0.08F),
		mob(EntityTypes.STRAY, Moves.RIME_SHARD, 0.05F), // its arrows slow you
		// Rare, far-off places
		chest(BuiltInLootTables.WOODLAND_MANSION, Moves.ARC_BOLT, 0.25F),
		chest(BuiltInLootTables.ANCIENT_CITY, Moves.ARC_BOLT, 0.15F),
		chest(BuiltInLootTables.END_CITY_TREASURE, Moves.ARC_BOLT, 0.15F),
		mob(EntityTypes.GUARDIAN, Moves.ARC_BOLT, 0.05F), // locks on and zaps from far away
		mob(EntityTypes.ELDER_GUARDIAN, Moves.ARC_BOLT, 0.50F),
		// Overgrown places
		chest(BuiltInLootTables.JUNGLE_TEMPLE, Moves.VINE_SNARE, 0.35F),
		chest(BuiltInLootTables.TRIAL_CHAMBERS_ENTRANCE, Moves.VINE_SNARE, 0.15F),
		mob(EntityTypes.BOGGED, Moves.VINE_SNARE, 0.05F), // covered in moss, and its arrows weaken you
		// Dark places
		chest(BuiltInLootTables.STRONGHOLD_LIBRARY, Moves.SHADOW_STEP, 0.30F),
		chest(BuiltInLootTables.ANCIENT_CITY, Moves.SHADOW_STEP, 0.10F),
		mob(EntityTypes.ENDERMAN, Moves.SHADOW_STEP, 0.03F)); // vanishes, and comes out behind you

	private ScrollLoot() {
	}

	private static Source chest(ResourceKey<LootTable> table, Move move, float chance) {
		return new Source(table, move, chance, false);
	}

	private static Source mob(EntityType<?> type, Move move, float chance) {
		return new Source(type.getDefaultLootTable().orElseThrow(), move, chance, true);
	}

	/** Adds to the game's own loot without replacing it. Loot changed by a data pack is left alone. */
	public static void register() {
		LootTableEvents.MODIFY.register((key, table, origin, registries) -> {
			if (!origin.isBuiltin()) {
				return;
			}
			for (Source source : SOURCES) {
				if (!source.table().equals(key) || !source.move().enabled()) {
					continue;
				}
				float rate = ServerSettings.current().scrollDropRate();
				float chance = Math.min(1, source.chance() * rate);
				LootPool.Builder pool = LootPool.lootPool().add(LootItem.lootTableItem(ModContent.scroll(source.move())));
				if (source.fromMob()) {
					// Only for player kills, so automatic mob farms do not hand out scrolls.
					pool.when(LootItemKilledByPlayerCondition.killedByPlayer());
					pool.when(LootItemRandomChanceWithEnchantedBonusCondition.randomChanceAndLootingBoost(
						registries.lookupOrThrow(Registries.ENCHANTMENT), chance, LOOTING_BONUS * rate));
				} else {
					pool.when(LootItemRandomChanceCondition.randomChance(chance));
				}
				table.withPool(pool);
			}
		});
	}
}

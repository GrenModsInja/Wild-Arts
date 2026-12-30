package wildarts;

import wildarts.move.Cinder;
import wildarts.move.Move;
import wildarts.move.Moves;
import wildarts.move.RimeShard;
import wildarts.move.TideStar;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** The items, projectile and creative tab this mod adds. */
public final class ModContent {
	private static final Map<String, Item> SCROLLS = new LinkedHashMap<>();

	/** Only used as the look of the flying shots, so players never hold them. */
	public static final Item TIDE_STAR_ITEM = item("tide_star", Item::new, new Item.Properties());
	public static final Item CINDER_ITEM = item("cinder", Item::new, new Item.Properties());
	public static final Item RIME_SHARD_ITEM = item("rime_shard", Item::new, new Item.Properties());

	public static final EntityType<TideStar> TIDE_STAR = projectile("tide_star", TideStar::new);
	public static final EntityType<Cinder> CINDER = projectile("cinder", Cinder::new);
	public static final EntityType<RimeShard> RIME_SHARD = projectile("rime_shard", RimeShard::new);

	private ModContent() {
	}

	public static void register() {
		for (Move move : Moves.all()) {
			SCROLLS.put(move.id(), item(move.id() + "_scroll",
				properties -> new MoveScrollItem(move, properties),
				new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
		}
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, WildArts.id("moves"),
			FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.wildarts"))
				.icon(() -> new ItemStack(scroll(Moves.TIDE_SHURIKEN)))
				.displayItems((parameters, output) -> Moves.all().stream()
					.filter(Move::enabled).forEach(move -> output.accept(scroll(move))))
				.build());
	}

	public static Item scroll(Move move) {
		return SCROLLS.get(move.id());
	}

	private static <T extends Entity> EntityType<T> projectile(String name, EntityType.EntityFactory<T> factory) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, WildArts.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
			EntityType.Builder.of(factory, MobCategory.MISC)
				.noLootTable().sized(0.4F, 0.4F).clientTrackingRange(4).updateInterval(10).build(key));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, WildArts.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}
}

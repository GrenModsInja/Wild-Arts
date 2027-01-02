package wildarts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.core.HolderLookup;

/** Lets a recipe file say "only load this while the move is turned on". */
public record MoveEnabledCondition(String move) implements ResourceCondition {
	private static final MapCodec<MoveEnabledCondition> CODEC =
		Codec.STRING.fieldOf("move").xmap(MoveEnabledCondition::new, MoveEnabledCondition::move);
	private static final ResourceConditionType<MoveEnabledCondition> TYPE =
		ResourceConditionType.create(WildArts.id("move_enabled"), CODEC);

	public static void register() {
		ResourceConditions.register(TYPE);
	}

	@Override
	public ResourceConditionType<?> getType() {
		return TYPE;
	}

	@Override
	public boolean test(HolderLookup.Provider registries) {
		return ServerSettings.move(move).enabled();
	}
}

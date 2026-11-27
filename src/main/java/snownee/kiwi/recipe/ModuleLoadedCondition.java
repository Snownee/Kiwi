package snownee.kiwi.recipe;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.Identifier;
import snownee.kiwi.Kiwi;

public record ModuleLoadedCondition(Identifier module) implements ResourceCondition {
	public static final ResourceConditionType<ModuleLoadedCondition> TYPE = ResourceConditionType.create(
			Kiwi.id("is_loaded"),
			RecordCodecBuilder.mapCodec(instance ->
					instance.group(Identifier.CODEC.fieldOf("module").forGetter(ModuleLoadedCondition::module))
							.apply(instance, ModuleLoadedCondition::new))
	);

	@Override
	public ResourceConditionType<?> getType() {
		return TYPE;
	}

	@Override
	public boolean test(HolderGetter.@Nullable Provider registryInfo) {
		return Kiwi.isLoaded(module);
	}
}

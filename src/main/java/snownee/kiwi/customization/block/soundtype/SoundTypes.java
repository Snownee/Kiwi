package snownee.kiwi.customization.block.soundtype;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.sounds.BlockSoundSet;

/**
 * Since 26.4 block sounds are data-driven: every {@link BlockSoundSet} lives in the {@code minecraft:block_sound_set}
 * registry and a block only stores a {@link ResourceKey} to it. Kiwi's {@code sound_type} field therefore accepts any
 * registered sound set id (vanilla ones may be referenced by their short name, e.g. {@code stone}) and the special
 * {@code minecraft:empty} value which makes the block completely silent.
 */
public final class SoundTypes {
	public static final Identifier EMPTY = Identifier.withDefaultNamespace("empty");
	public static final Codec<Optional<ResourceKey<BlockSoundSet>>> CODEC = Identifier.CODEC.comapFlatMap(
			id -> DataResult.success(EMPTY.equals(id) ? Optional.empty() : Optional.of(ResourceKey.create(
					Registries.BLOCK_SOUND_SET,
					id))),
			optional -> optional.map(ResourceKey::identifier).orElse(EMPTY));
}

package snownee.kiwi.customization.builder;

import java.util.List;
import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import snownee.kiwi.customization.CustomizationRegistries;

public interface BuilderRule {
	Codec<BuilderRule> CODEC = Codec.lazyInitialized(() -> CustomizationRegistries.BUILDER_RULE.byNameCodec()
			.dispatch(BuilderRule::type, Type::codec));

	Type<?> type();

	Stream<Block> relatedBlocks();

	boolean matches(Player player, ItemStack itemStack, BlockState blockState);

	void apply(UseOnContext context, List<BlockPos> positions);

	List<BlockPos> searchPositions(BlockState blockState, UseOnContext context);

	default void playPlaceSound(Player player, BlockState blockState) {
		BlockSoundSet soundSet = blockState.getSounds(player.level());
		soundSet.placeSound().ifPresent(sound -> player.level().playSound(
				null,
				player.getX(),
				player.getY(),
				player.getZ(),
				sound,
				SoundSource.BLOCKS,
				(soundSet.volume() + 1.0F) / 2.0F,
				soundSet.pitch() * 0.8F));
	}

	record Type<T extends BuilderRule>(MapCodec<T> codec) {}
}

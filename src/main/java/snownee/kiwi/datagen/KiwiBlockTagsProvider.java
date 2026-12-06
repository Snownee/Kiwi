package snownee.kiwi.datagen;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import snownee.kiwi.util.GameObjectLookup;

public abstract class KiwiBlockTagsProvider extends FabricTagsProvider.BlockTagsProvider {
	protected final FabricPackOutput output;

	public KiwiBlockTagsProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registryLookupFuture) {
		super(output, registryLookupFuture);
		this.output = output;
	}

	@Override
	protected CompletableFuture<HolderLookup.Provider> createContentsProvider() {
		return lookupProvider.thenApply(registries -> {
			builders.clear();
			addGenericTags(registries);
			addTags(registries);
			return registries;
		});
	}

	protected void addGenericTags(HolderLookup.Provider registries) {
		List<Block> blocks = GameObjectLookup.all(registries, Registries.BLOCK, output.getModId()).toList();
		List<Block> replaceableBlocks = blocks.stream().filter(block -> block.defaultBlockState().canBeReplaced()).toList();
		if (!replaceableBlocks.isEmpty()) {
			tag(BlockTags.REPLACEABLE).addAll(toResourceKeys(replaceableBlocks));
		}
		List<Block> motionBlockingBlocks = blocks.stream().filter(this::isMotionBlocking).toList();
		if (!motionBlockingBlocks.isEmpty()) {
			tag(BlockTags.BLOCKS_MOTION_NO_LEAVES).addAll(toResourceKeys(motionBlockingBlocks));
		}
	}

	@SuppressWarnings("deprecation")
	protected boolean isMotionBlocking(Block block) {
		// leaves are added back to #minecraft:blocks_motion through #minecraft:leaves, so they must stay out of
		// #minecraft:blocks_motion_no_leaves
		if (block instanceof LeavesBlock) {
			return false;
		}
		BlockState state = block.defaultBlockState();
		// BlockStateBase#isSolid is the legacy definition that #minecraft:blocks_motion was carved out of
		return !state.canBeReplaced() && state.isSolid();
	}

	private static Stream<ResourceKey<Block>> toResourceKeys(List<Block> blocks) {
		return blocks.stream().map(block -> BuiltInRegistries.BLOCK.getResourceKey(block).orElseThrow());
	}
}
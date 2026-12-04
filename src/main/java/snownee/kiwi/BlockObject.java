package snownee.kiwi;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class BlockObject<T extends Block> extends KiwiGO<T> implements ItemLike {
	private final boolean inheritItem;
	private @Nullable Function<Block.Properties, T> factory;
	private @Nullable Supplier<Block> copyFrom;
	private @Nullable Block copySourceBlock;

	public BlockObject(Function<Block.Properties, T> factory, @Nullable Supplier<Block> copyFrom) {
		this(factory, copyFrom, true);
	}

	public BlockObject(Function<Block.Properties, T> factory, @Nullable Supplier<Block> copyFrom, boolean inheritItem) {
		super(null);
		this.factory = Objects.requireNonNull(factory);
		this.copyFrom = copyFrom;
		this.inheritItem = inheritItem;
	}

	@Override
	public T preRegister(Identifier id) {
		//noinspection unchecked
		setKey((ResourceKey<T>) ResourceKey.create(Registries.BLOCK, id));
		return getOrCreate();
	}

	@Override
	public T getOrCreate() {
		if (value == null) {
			Objects.requireNonNull(factory);
			BlockBehaviour.Properties properties;
			if (copyFrom != null) {
				copySourceBlock = Objects.requireNonNull(copyFrom.get());
				properties = BlockBehaviour.Properties.ofFullCopy(copySourceBlock);
			} else {
				properties = BlockBehaviour.Properties.of();
			}
			//noinspection unchecked,NullableProblems
			properties.setId((ResourceKey<Block>) resourceKey());
			value = Objects.requireNonNull(factory.apply(properties));
			factory = null;
			copyFrom = null;
		}
		return get();
	}

	boolean inheritItem() {
		return inheritItem;
	}

	@Nullable
	Block copySourceBlock() {
		return copySourceBlock;
	}

	@Override
	public Item asItem() {
		return get().asItem();
	}

	@Override
	public ResourceKey<? extends Registry<?>> findRegistry() {
		return Registries.BLOCK;
	}
}

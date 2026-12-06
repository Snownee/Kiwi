package snownee.kiwi.item;

import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import snownee.kiwi.Kiwi;

/**
 * Copies default item data (crafting remainder and data components) from the item of the block that a
 * {@link snownee.kiwi.BlockObject} copies its block properties from.
 *
 * <p>Data components can only be read after Minecraft binds them at datapack load time, so that part is deferred
 * to {@link #applyPendingCopies()}, which the platform invokes when default item components become available.
 */
public final class BlockItemCopies {
	private static final Map<Block, Item> KNOWN_ITEMS = Maps.newHashMap();
	private static final Map<Item, Block> COMPONENT_SOURCES = Maps.newHashMap();
	private static final Set<Block> WARNED = Sets.newHashSet();

	private BlockItemCopies() {
	}

	public static void remember(Block block, Item item) {
		KNOWN_ITEMS.put(block, item);
	}

	public static void copyCraftingRemainder(Item.Properties builder, Block block, Block sourceBlock) {
		if (sourceBlock == block) {
			return;
		}
		Item source = findItem(sourceBlock);
		if (source == null) {
			if (WARNED.add(sourceBlock)) {
				Kiwi.LOGGER.warn(
						"Block {} copies from {}, but no item was found for it; the crafting remainder will not be copied",
						BuiltInRegistries.BLOCK.getKey(block),
						BuiltInRegistries.BLOCK.getKey(sourceBlock));
			}
			return;
		}
		ItemStackTemplate remainder = source.getCraftingRemainder();
		if (remainder != null) {
			builder.craftRemainder(remainder);
			Kiwi.LOGGER.debug("Copied crafting remainder from {} to {}", source, block);
		}
	}

	public static void trackComponentCopy(Item item, Block sourceBlock) {
		COMPONENT_SOURCES.put(item, sourceBlock);
	}

	@SuppressWarnings("removal")
	public static void applyPendingCopies() {
		if (COMPONENT_SOURCES.isEmpty()) {
			return;
		}
		for (Map.Entry<Item, Block> entry : COMPONENT_SOURCES.entrySet()) {
			Item target = entry.getKey();
			Item source = findItem(entry.getValue());
			if (source == null || source == target) {
				continue;
			}
			Holder.Reference<Item> targetHolder = target.builtInRegistryHolder();
			Holder.Reference<Item> sourceHolder = source.builtInRegistryHolder();
			if (!targetHolder.areComponentsBound() || !sourceHolder.areComponentsBound()) {
				continue;
			}
			DataComponentMap.Builder builder = DataComponentMap.builder().addAll(targetHolder.components());
			for (TypedDataComponent<?> component : sourceHolder.components()) {
				DataComponentType<?> type = component.type();
				if (type == DataComponents.ITEM_NAME || type == DataComponents.ITEM_MODEL) {
					continue;
				}
				setComponent(builder, component);
			}
			targetHolder.bindComponents(builder.build());
			Kiwi.LOGGER.debug("Copied data components from {} to {}", source, target);
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void setComponent(DataComponentMap.Builder builder, TypedDataComponent<?> component) {
		builder.set((DataComponentType) component.type(), component.value());
	}

	private static @Nullable Item findItem(Block block) {
		Item item = KNOWN_ITEMS.get(block);
		if (item != null) {
			return item;
		}
		item = Item.BY_BLOCK.get(block);
		if (item != null) {
			KNOWN_ITEMS.put(block, item);
			return item;
		}
		for (Item candidate : BuiltInRegistries.ITEM) {
			if (candidate instanceof BlockItem blockItem && blockItem.getBlock() == block) {
				KNOWN_ITEMS.put(block, candidate);
				return candidate;
			}
		}
		return null;
	}
}

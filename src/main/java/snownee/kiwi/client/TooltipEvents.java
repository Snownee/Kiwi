package snownee.kiwi.client;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.Codec;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import snownee.kiwi.Kiwi;
import snownee.kiwi.KiwiClientConfig;
import snownee.kiwi.config.KiwiConfigManager;
import snownee.kiwi.item.ModBlockItem;
import snownee.kiwi.item.ModItem;
import snownee.kiwi.loader.Platform;
import snownee.kiwi.util.KUtil;
import snownee.kiwi.util.client.SmartKey;

public final class TooltipEvents {
	public static final Identifier DISABLE_DEBUG_TOOLTIP = Kiwi.id("disable_debug_tooltip");
	public static final Set<Item> CUSTOM_TOOLTIP_ITEMS = Sets.newConcurrentHashSet();
	private static final DebugTooltipCache cache = new DebugTooltipCache();
	private static boolean firstSeenDebugTooltip = true;
	private static long latestPressF3;
	private static boolean holdAlt;
	private static long holdAltStart;
	private static boolean showTagsBeforeAlt;

	private TooltipEvents() {
	}

	public static void globalTooltip(ItemStack stack, List<Component> tooltip, TooltipFlag flag) {
		Item item = stack.getItem();
		//TODO improve it in future versions
		if (KiwiClientConfig.globalTooltip || item instanceof ModItem || item instanceof ModBlockItem ||
				CUSTOM_TOOLTIP_ITEMS.contains(item)) {
			ModItem.addTip(stack, tooltip, flag);
		}
	}

	public static void debugTooltip(ItemStack itemStack, Item.TooltipContext context, TooltipFlag flag, List<Component> tooltip) {
		if (!flag.isAdvanced()) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		long millis = Util.getMillis();
		if (KiwiClientConfig.f3CopyInInventory && mc.player != null && millis - latestPressF3 > 500 &&
				InputConstants.isKeyDown(InputConstants.KEY_F3)) {
			latestPressF3 = millis;
			MutableComponent component = Component.literal(BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString());
			mc.keyboardHandler.setClipboard(component.getString());
			mc.player.sendSystemMessage(KUtil.clickToCopy(component));
			if (KiwiClientConfig.printDataComponentsWhenCopy) {
				try {
					printDataComponents(itemStack, context.registries());
				} catch (Exception e) {
					mc.player.sendSystemMessage(Component.literal("Failed to print data components: " + e));
					Kiwi.LOGGER.error("Failed to print data components", e);
				}
			}
			mc.debugEntries.toggleDebugOverlay();
		}

		if (KiwiClientConfig.hideDataComponentsTooltip) {
			tooltip.removeIf(c -> c.getContents() instanceof TranslatableContents &&
					"item.components".equals(((TranslatableContents) c.getContents()).getKey()));
		}
		if (KiwiClientConfig.tagsTooltip) {
			cache.maybeUpdateTags(itemStack);
			boolean alt = SmartKey.hasAltDown();
			if (!holdAlt && alt) {
				holdAltStart = millis;
				showTagsBeforeAlt = cache.showTags;
			} else if (holdAlt && !alt) {
				if (cache.showTags && millis - holdAltStart < 500) {
					cache.pageNow += SmartKey.hasControlDown() ? -1 : 1;
					cache.needUpdatePreferredType = true;
				}
			}
			if (alt && millis - holdAltStart >= 500) {
				cache.showTags = !showTagsBeforeAlt;
				cache.lastShowTags = millis;
			}
			holdAlt = alt;

			if (!cache.pages.isEmpty()) {
				trySendTipMsg(mc);
				cache.appendTagsTooltip(tooltip);
			}
		}
	}

	private static void printDataComponents(ItemStack itemStack, HolderLookup.@Nullable Provider registries) {
		if (registries == null) {
			return;
		}
		List<DataComponentType<?>> list = itemStack.getComponents()
				.keySet()
				.stream()
				.sorted(Comparator.<DataComponentType<?>, Boolean>comparing(DataComponentType::isTransient)
						.thenComparing($ -> Objects.equals(
								itemStack.getComponents().get($),
								DataComponents.COMMON_ITEM_COMPONENTS.get($)))
						.thenComparing($ -> Objects.requireNonNull(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey($))))
				.toList();
		Font font = Minecraft.getInstance().font;
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		for (DataComponentType<?> type : list) {
			Identifier id = Objects.requireNonNull(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type));
			Component hoverText;
			boolean isTransient = type.isTransient();
			if (isTransient) {
				hoverText = Component.literal("<transient>");
			} else {
				//noinspection unchecked
				hoverText = NbtUtils.toPrettyComponent(((Codec<Object>) type.codecOrThrow())
						.encodeStart(ops, itemStack.get(type)).getOrThrow()).copy().withStyle(ChatFormatting.WHITE);
			}
			ChatFormatting color;
			if (isTransient) {
				color = ChatFormatting.YELLOW;
			} else if (Objects.equals(itemStack.getComponents().get(type), DataComponents.COMMON_ITEM_COMPONENTS.get(type))) {
				color = ChatFormatting.GRAY;
			} else {
				color = ChatFormatting.GREEN;
			}
			Component value;
			if (font.width(hoverText) > 300) {
				FormattedText text = font.substrByWidth(hoverText, 300);
				List<MutableComponent> parts = Lists.newArrayList();
				text.visit(
						(style, s) -> {
							parts.add(Component.literal(s).setStyle(style));
							return Optional.empty();
						}, Unit.INSTANCE, Style.EMPTY);
				value = parts.stream().reduce(Component.empty(), MutableComponent::append).append(Component.literal("...")
						.withStyle(ChatFormatting.GRAY));
			} else {
				value = hoverText;
			}

			Objects.requireNonNull(Minecraft.getInstance().player).sendSystemMessage(
					KUtil.clickToCopy(
							Component.literal("- %s: ".formatted(id)).withStyle(color).append(value),
							hoverText,
							hoverText.getString()));
		}
	}

	private static void trySendTipMsg(Minecraft mc) {
		if (firstSeenDebugTooltip && mc.player != null) {
			firstSeenDebugTooltip = false;
			if (KiwiClientConfig.debugTooltipMsg) {
				MutableComponent clickHere = Component.translatable("tip.kiwi.click_here")
						.withStyle($ -> $.withClickEvent(new ClickEvent.Custom(DISABLE_DEBUG_TOOLTIP, Optional.empty())));
				mc.player.sendSystemMessage(
						Component.translatable("tip.kiwi.debug_tooltip", clickHere.withStyle(ChatFormatting.AQUA)));
				KiwiClientConfig.debugTooltipMsg = false;
				KiwiConfigManager.getHandler(KiwiClientConfig.class).save();
			}
		}
	}

	private static class DebugTooltipCache {
		private final List<String> pageTypes = Lists.newArrayList();
		private final List<List<String>> pages = Lists.newArrayList();
		private final List<List<String>> translatedPages = Lists.newArrayList();
		private int pageNow = 0;
		private ItemStack itemStack = ItemStack.EMPTY;
		private boolean showTags;
		private long lastShowTags;
		private @Nullable String preferredType;
		public boolean needUpdatePreferredType;

		public void maybeUpdateTags(ItemStack itemStack) {
			if (this.itemStack == itemStack) {
				return;
			}
			this.itemStack = itemStack;
			pages.clear();
			translatedPages.clear();
			pageTypes.clear();
			pageNow = 0;
			try {
				addPages("item", itemStack.tags());
				Item item = itemStack.getItem();
				Block block = Block.byItem(item);
				if (block != Blocks.AIR) {
					addPages("block", getTags(BuiltInRegistries.BLOCK, block));
				}
				ClientLevel level = Minecraft.getInstance().level;
				EntityType<?> spawnEggType = level == null ? null : TypedEntityData.getType(itemStack);
				if (spawnEggType != null) {
					addPages("entity_type", getTags(BuiltInRegistries.ENTITY_TYPE, spawnEggType));
				} else if (item instanceof BucketItem bucketItem) {
					addPages("fluid", getTags(BuiltInRegistries.FLUID, Platform.getFluidFromBucket(bucketItem)));
				}
				for (int i = 0; i < pages.size(); i++) {
					if (pageTypes.get(i).equals(preferredType)) {
						pageNow = i;
						break;
					}
				}
			} catch (Exception _) {
			}
		}

		private static <T> Stream<TagKey<T>> getTags(Registry<T> registry, T object) {
			return registry.getResourceKey(object).flatMap(registry::get).stream().flatMap(Holder::tags);
		}

		public void addPages(String type, Stream<? extends TagKey<?>> stream) {
			List<? extends TagKey<?>> tags = stream.sorted(Comparator.comparing((TagKey<?> $) -> $.location())).toList();
			if (tags.isEmpty()) {
				return;
			}
			int i = 0;
			List<String> page = Lists.newArrayList();
			List<String> translatedPage = Lists.newArrayList();
			for (TagKey<?> tag : tags) {
				page.add("#" + tag.location());
				String translationKey = Platform.getTagTranslationKey(tag);
				if (Language.getInstance().has(translationKey)) {
					translatedPage.add("#" + I18n.get(translationKey));
				} else {
					translatedPage.add("#" + tag.location());
				}
				if (++i == KiwiClientConfig.tagsTooltipTagsPerPage) {
					pages.add(page);
					translatedPages.add(translatedPage);
					pageTypes.add(type);
					page = Lists.newArrayList();
					translatedPage = Lists.newArrayList();
					i = 0;
				}
			}
			if (!page.isEmpty()) {
				pages.add(page);
				translatedPages.add(translatedPage);
				pageTypes.add(type);
			}
		}

		public void appendTagsTooltip(List<Component> tooltip) {
			if (pages.isEmpty()) {
				return;
			}
			if (showTags && Util.getMillis() - lastShowTags > 60000) {
				showTags = false;
			}
			if (!showTags) {
				if (KiwiClientConfig.tagsTooltipAppendKeybindHint) {
					findIdLine(tooltip, i -> tooltip.set(i, tooltip.get(i).copy().append(" (alt)")));
				}
				return;
			}
			lastShowTags = Util.getMillis();
			List<Component> sub = Lists.newArrayList();
			pageNow = Math.floorMod(pageNow, pages.size());
			if (needUpdatePreferredType) {
				needUpdatePreferredType = false;
				preferredType = pageTypes.get(pageNow);
			}
			boolean showTranslatedTags = KiwiClientConfig.showTranslatedTagsByDefault ^ SmartKey.hasControlDown();
			List<String> page = showTranslatedTags ? translatedPages.get(pageNow) : pages.get(pageNow);
			for (String tag : page) {
				sub.add(Component.literal(tag).withStyle(ChatFormatting.DARK_GRAY));
			}
			int index = findIdLine(
					tooltip, i -> {
						String type = pageTypes.get(pageNow);
						tooltip.set(i, tooltip.get(i).copy().append(" (%s/%s...%s)".formatted(pageNow + 1, pages.size(), type)));
					});
			index = index == -1 ? tooltip.size() : index + 1;
			tooltip.addAll(index, sub);
		}

		private int findIdLine(List<Component> tooltip, IntConsumer consumer) {
			String id = BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString();
			for (int i = 0; i < tooltip.size(); i++) {
				Component component = tooltip.get(i);
				if (component.getString().equals(id)) {
					consumer.accept(i);
					return i;
				}
			}
			return -1;
		}
	}
}

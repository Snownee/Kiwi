package snownee.kiwi.loader;

import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.fabricmc.fabric.impl.resource.conditions.ResourceConditionsImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.material.Fluid;
import snownee.kiwi.Kiwi;
import snownee.kiwi.util.resource.OneTimeLoader;

public final class Platform implements DedicatedServerModInitializer {
	public enum ConditionDecision {
		ALLOW, SKIP
	}

	private static final Pattern VERSION_PATTERN = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+).*?$");
	private static final boolean DATA_GEN = System.getProperty("fabric-api.datagen") != null;

	public static boolean isModLoaded(String id) {
		return FabricLoader.getInstance().isModLoaded(id);
	}

	public static String getModName(String id) {
		return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getName();
	}

	public static String getModDescription(String id) {
		return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getDescription();
	}

	public static Optional<Path> findResource(String id, String path) {
		return FabricLoader.getInstance().getModContainer(id).orElseThrow().findPath(path);
	}

	public static boolean isPhysicalClient() {
		return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
	}

	public static MinecraftServer getServer() {
		return Kiwi.currentServer;
	}

	public static boolean isProduction() {
		return !FabricLoader.getInstance().isDevelopmentEnvironment();
	}

	public static boolean isDataGen() {
		return DATA_GEN;
	}

	public static int[] getVersionNumber(String id) {
		ModContainer container = FabricLoader.getInstance().getModContainer(id).orElseThrow();
		String version = container.getMetadata().getVersion().getFriendlyString();
		Matcher matcher = VERSION_PATTERN.matcher(version);
		if (matcher.matches()) {
			try {
				return new int[]{
						Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(3))};
			} catch (Exception ignored) {
			}
		}
		return new int[]{0, 0, 0};
	}

	public static Path getGameDir() {
		return FabricLoader.getInstance().getGameDir();
	}

	public static Path getConfigDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	public static @Nullable ItemStackTemplate getCraftingRemainingItem(ItemStack stack) {
		return stack.getCraftingRemainder();
	}

	public static boolean isFakePlayer(Player player) {
		return player instanceof FakePlayer;
	}

	public static Packet<ClientGamePacketListener> defaultAddEntityPacket(Entity entity, ServerEntity serverEntity) {
		return new ClientboundAddEntityPacket(entity, serverEntity);
	}

	public static boolean isCurativeItem(MobEffectInstance effectInstance, ItemStack stack) {
		return stack.is(ConventionalItemTags.MILK_BUCKETS);
	}

	public static boolean isShearsLeftClickable(ItemStack stack) {
		return stack.is(ConventionalItemTags.SHEAR_TOOLS);
	}

	public static boolean isShearsRightClickable(ItemStack stack) {
		return stack.is(ConventionalItemTags.SHEAR_TOOLS);
	}

	public static Fluid getFluidFromBucket(BucketItem item) {
		return item.content;
	}

	public static MutableComponent format(String s, Object... objects) {
		try {
			return Component.literal(MessageFormat.format(I18n.get(s), objects));
		} catch (Exception e) {
			return Component.translatable(s, objects);
		}
	}

	public static String getTagTranslationKey(TagKey<?> tagKey) {
		return tagKey.getTranslationKey();
	}

	public static Platform.Type getPlatform() {
		return Type.Fabric;
	}

	public static Platform.Type getPlatformSeries() {
		return Type.Fabric;
	}

	private static final List<Item> VILLAGER_COMPOSTABLES = new CopyOnWriteArrayList<>(List.of(Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS));

	public static void setFireInfo(Block blockIn, int spread, int burn) {
		FireBlock fire = (FireBlock) Blocks.FIRE;
		fire.igniteOdds.put(blockIn, spread);
		fire.burnOdds.put(blockIn, burn);
	}

	public static void registerVillagerCompostable(ItemLike item) {
		Item itemValue = item.asItem();
		if (!VILLAGER_COMPOSTABLES.contains(itemValue)) {
			VILLAGER_COMPOSTABLES.add(itemValue);
		}
	}

	/**
	 * Items a villager is willing to put into a composter. Since 26.4 Fabric API no longer ships
	 * VillagerInteractionRegistries, so Kiwi keeps the list and a mixin feeds it to {@code WorkAtComposter}.
	 */
	public static List<Item> getVillagerCompostables() {
		return VILLAGER_COMPOSTABLES;
	}

	@SuppressWarnings("UnstableApiUsage")
	public static <T> DataResult<ConditionDecision> applyResourceConditions(
			Identifier file,
			Dynamic<T> dynamic,
			OneTimeLoader.Context context) {
		boolean debugLogEnabled = ResourceConditionsImpl.LOGGER.isDebugEnabled();

		Optional<Dynamic<T>> optionalDynamic = dynamic.get(ResourceConditions.CONDITIONS_KEY).result();
		if (optionalDynamic.isEmpty()) {
			return DataResult.success(ConditionDecision.ALLOW);
		}

		return ResourceCondition.CONDITION_CODEC.parse(optionalDynamic.get()).map(conditions -> {
			boolean matched = conditions.test(context.registryLookup);

			if (debugLogEnabled) {
				String verdict = matched ? "Allowed" : "Rejected";
				ResourceConditionsImpl.LOGGER.debug("{} resource of file {}", verdict, file);
			}

			return matched ? ConditionDecision.ALLOW : ConditionDecision.SKIP;
		}).mapError($ -> "Failed to parse native conditions in " + file + ": " + $);
	}

	public static <I extends RecipeInput, T extends Recipe<I>> Collection<RecipeHolder<T>> getRecipes(
			RecipeManager recipeManager,
			RecipeType<T> recipeType) {
		return recipeManager.getAllOfType(recipeType);
	}

	/**
	 * Registers a callback that runs after the game binds the default data components of items.
	 * On Fabric this is {@link DefaultItemComponentEvents#MODIFY}. Implementations on other loaders can map it to
	 * their equivalent event (e.g. NeoForge's {@code DefaultDataComponentsBoundEvent}).
	 */
	public static void onDefaultItemComponentsBound(Runnable action) {
		DefaultItemComponentEvents.MODIFY.register(_ -> action.run());
	}

	@Override
	public void onInitializeServer() {
		// a hack to make sure our mod is loaded after all other mods,
		// so that other mods can call `enableDataModule` in their `onInitialize` method
		Kiwi.onInitialize();
	}

	public enum Type {
		Vanilla, Fabric, Quilt, Forge, NeoForge
	}

}

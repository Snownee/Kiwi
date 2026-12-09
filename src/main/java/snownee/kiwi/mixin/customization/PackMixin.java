package snownee.kiwi.mixin.customization;

import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.google.common.collect.Sets;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.server.packs.repository.Pack;

/**
 * Pack metadata is re-read from disk on every pack reload, and Kiwi's customization packs alone go through several
 * reloads while the game starts. A pack whose metadata cannot be parsed therefore spams
 * "Error reading pack metadata, attempting fallback type" with a full stack trace for a pack that is still going to be
 * loaded with fallback metadata. Keep the first warning per pack and drop the repeats.
 */
@Mixin(Pack.class)
public class PackMixin {
	@Unique
	private static final ThreadLocal<@Nullable String> KIWI_CURRENT_PACK = new ThreadLocal<>();
	@Unique
	private static final Set<String> KIWI_WARNED_PACKS = Sets.newConcurrentHashSet();

	@Inject(method = "readPackMetadata", at = @At("HEAD"))
	private static void kiwi$rememberPack(
			PackLocationInfo location,
			Pack.ResourcesSupplier resources,
			PackFormat currentPackVersion,
			PackType packType,
			CallbackInfoReturnable<Pack.Metadata> cir) {
		KIWI_CURRENT_PACK.set(location.id());
	}

	@WrapOperation(
			method = "readPackMetadata",
			at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;warn(Ljava/lang/String;Ljava/lang/Throwable;)V"))
	private static void kiwi$warnAboutBrokenPackOnce(
			Logger logger,
			String message,
			Throwable throwable,
			Operation<Void> original) {
		String packId = KIWI_CURRENT_PACK.get();
		if (packId != null && !KIWI_WARNED_PACKS.add(packId)) {
			return;
		}
		original.call(logger, message, throwable);
	}
}

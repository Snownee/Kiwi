package snownee.kiwi.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
	@Shadow
	private float scrollOffs;

	@Unique
	private static float persistentScrollOffs = 0;

	@Inject(method = "removed", at = @At("HEAD"))
	private void kiwi$saveScrollOffs(CallbackInfo ci) {
		persistentScrollOffs = this.scrollOffs;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void kiwi$restoreScrollOffs(CallbackInfo ci) {
		this.scrollOffs = persistentScrollOffs;
		((CreativeModeInventoryScreen) (Object) this).getMenu().scrollTo(this.scrollOffs);
	}
}

package snownee.kiwi.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;

import net.minecraft.client.gui.render.GuiItemAtlas;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.util.ARGB;
import snownee.kiwi.util.client.FadedItems;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
	@Shadow
	@Final
	private GuiRenderState renderState;

	@Inject(method = "submitBlitFromItemAtlas", at = @At("HEAD"), cancellable = true)
	private void kiwi$fadeItem(GuiItemRenderState itemState, GuiItemAtlas.SlotView slotView, CallbackInfo ci) {
		Float alpha = FadedItems.take(itemState);
		if (alpha == null || alpha >= 1F) {
			return;
		}
		renderState.addBlitToCurrentLayer(new BlitRenderState(
				RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
				TextureSetup.singleTexture(slotView.textureView(), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
				itemState.pose(),
				itemState.x(),
				itemState.y(),
				itemState.x() + 16,
				itemState.y() + 16,
				slotView.u0(),
				slotView.u1(),
				slotView.v0(),
				slotView.v1(),
				// the atlas stores premultiplied colors, so the tint has to be premultiplied too:
				// (1,1,1,a) would add the item at full brightness instead of blending it
				ARGB.colorFromFloat(alpha, alpha, alpha, alpha),
				itemState.scissorArea(),
				null));
		ci.cancel();
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void kiwi$clearFadedItems(GpuBufferSlice fogBuffer, CallbackInfo ci) {
		FadedItems.clear();
	}
}

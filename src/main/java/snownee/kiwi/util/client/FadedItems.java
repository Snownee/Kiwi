package snownee.kiwi.util.client;

import java.util.IdentityHashMap;
import java.util.Map;

import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import snownee.kiwi.util.KUtil;

/**
 * Draws GUI items, together with their count and durability bar, at an arbitrary opacity.
 * <p>
 * The icon is submitted like any other GUI item, and {@code GuiRendererMixin} then replaces the opaque blit of the item
 * atlas with one tinted by the registered alpha. The atlas is baked with a depth buffer, so a slot only holds the surface
 * nearest to the camera and no hidden face shows through the picture while it fades. The decorations cannot be tinted by
 * the renderer, so they are drawn here, with {@link KUtil#applyAlpha(int, float)}, mirroring
 * {@link GuiGraphicsExtractor#itemDecorations(Font, ItemStack, int, int)}.
 */
public final class FadedItems {
	private static final Map<GuiItemRenderState, Float> ALPHAS = new IdentityHashMap<>();

	private FadedItems() {
	}

	/**
	 * Draws {@code stack} at ({@code x}, {@code y}) with the given opacity. An {@code alpha} at or above 1 falls back to
	 * vanilla rendering, so callers can fade an item in and out without branching.
	 * <p>
	 * Count text and the durability bar are drawn too, so this replaces {@code graphics.item} plus
	 * {@code graphics.itemDecorations}, not {@code graphics.item} alone. Items whose model is too big for a 16x16 slot
	 * are not drawn from the atlas at all and therefore stay opaque.
	 *
	 * @param alpha the opacity, 0 being fully transparent and 1 being fully opaque
	 */
	public static void renderItem(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, float alpha) {
		if (stack.isEmpty() || alpha <= 0F) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (alpha >= 1F) {
			graphics.item(stack, x, y);
			graphics.itemDecorations(mc.font, stack, x, y);
			return;
		}
		TrackingItemStackRenderState item = new TrackingItemStackRenderState();
		mc.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.GUI, mc.level, mc.player, 0);
		GuiItemRenderState state = new GuiItemRenderState(new Matrix3x2f(graphics.pose()), item, x, y, graphics.scissorStack.peek());
		graphics.guiRenderState.addItem(state);
		ALPHAS.put(state, alpha);
		renderDecorations(graphics, stack, x, y, alpha);
	}

	/**
	 * Mirror of {@code GuiGraphicsExtractor}'s private item bar, cooldown and count methods, tinted by {@code alpha}.
	 */
	private static void renderDecorations(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, float alpha) {
		if (stack.isBarVisible()) {
			int left = x + 2;
			int top = y + 13;
			graphics.fill(left, top, left + 13, top + 2, KUtil.applyAlpha(-16777216, alpha));
			graphics.fill(left, top, left + stack.getBarWidth(), top + 1, KUtil.applyAlpha(ARGB.opaque(stack.getBarColor()), alpha));
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player != null) {
			float cooldown = player.getCooldowns().getCooldownPercent(stack, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
			if (cooldown > 0F) {
				int top = y + Mth.floor(16.0F * (1.0F - cooldown));
				int bottom = top + Mth.ceil(16.0F * cooldown);
				graphics.fill(x, top, x + 16, bottom, KUtil.applyAlpha(Integer.MAX_VALUE, alpha));
			}
		}
		if (stack.getCount() != 1) {
			String amount = String.valueOf(stack.getCount());
			Font font = mc.font;
			graphics.text(font, amount, x + 19 - 2 - font.width(amount), y + 6 + 3, KUtil.applyAlpha(-1, alpha), true);
		}
	}

	/**
	 * Returns the opacity registered for {@code state} and forgets it. Called by {@code GuiRendererMixin}.
	 */
	public static @Nullable Float take(GuiItemRenderState state) {
		return ALPHAS.remove(state);
	}

	/**
	 * Forgets the opacities that were never consumed, for items that end up somewhere else than in the atlas.
	 */
	public static void clear() {
		ALPHAS.clear();
	}
}

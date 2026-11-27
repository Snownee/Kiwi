package snownee.kiwi.mixin;

import java.util.List;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.world.entity.ai.behavior.WorkAtComposter;
import net.minecraft.world.item.Item;
import snownee.kiwi.loader.Platform;

@Mixin(WorkAtComposter.class)
public class WorkAtComposterMixin {
	@Redirect(
			method = "compostItems",
			at = @At(
					value = "FIELD",
					target = "Lnet/minecraft/world/entity/ai/behavior/WorkAtComposter;COMPOSTABLE_ITEMS:Ljava/util/List;",
					opcode = Opcodes.GETSTATIC))
	private static List<Item> kiwi$compostableItems() {
		return Platform.getVillagerCompostables();
	}
}

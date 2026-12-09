package snownee.kiwi.util.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;

public class SmartKeyTest {
	@Test
	void defaultKeyIsUnbound() {
		SmartKey smartKey = new SmartKey.Builder("key.kiwi.test", KeyMapping.Category.GAMEPLAY).build();
		assertTrue(smartKey.isUnbound(), "a SmartKey without an explicit key must be unbound");
		// KeyMapping.setAll() reads InputConstants.isKeyDown(key.getValue()) for every mapping that claims to be bound,
		// so an invalid sentinel (-1 in the GLFW days) would make the mouse grab crash on SDL input
		assertEquals(InputConstants.UNKNOWN.getValue(), smartKey.key.getValue());
	}

	@Test
	void invalidPersistedKeyIsUnbound() {
		SmartKey smartKey = new SmartKey.Builder("key.kiwi.test2", KeyMapping.Category.GAMEPLAY).build();
		// older versions persisted the unbound builders button as key.keyboard.-1 in options.txt
		smartKey.setKey(InputConstants.Type.KEYBOARD.getOrCreate(-1));
		assertTrue(smartKey.isUnbound(), "an invalid persisted binding must be turned into an unbound key");
		assertEquals(InputConstants.UNKNOWN.getValue(), smartKey.key.getValue());
	}
}

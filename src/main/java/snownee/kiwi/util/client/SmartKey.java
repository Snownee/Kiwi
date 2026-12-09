package snownee.kiwi.util.client;

import java.util.function.BooleanSupplier;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.util.Util;

public class SmartKey extends KeyMapping {
	private static final boolean ON_OSX = Util.getPlatform() == Util.OS.OSX;
	//	private static final Logger LOGGER = LogUtils.getLogger();
	private static final int SDL_KEYBOARD_KEY_COUNT = 512; // SDL_SCANCODE_COUNT
	private static final long SHORT_PRESS_MAX_MS = 200;
	private static final long DOUBLE_PRESS_INTERVAL_MS = 200;
	private static final long LONG_PRESS_MIN_MS = 400;
	protected long pressSince = -1;
	protected long lastShortPress = -1;
	protected State state = State.Idle;
	private final @Nullable BooleanSupplier onShortPress;
	private final @Nullable BooleanSupplier onLongPress;
	private final @Nullable BooleanSupplier onDoublePress;
	private final @Nullable BooleanSupplier hasDoublePress;
	private final long longPressMinMs;

	private SmartKey(Builder builder) {
		super(builder.name, builder.type, builder.keyCode, builder.category);
		this.onShortPress = builder.onShortPress;
		this.onLongPress = builder.onLongPress;
		this.onDoublePress = builder.onDoublePress;
		this.hasDoublePress = builder.hasDoublePress;
		this.longPressMinMs = builder.longPressMinMs;
	}

	/**
	 * 26.3 reads key states from SDL's scancode array, so a persisted binding such as {@code key.keyboard.-1} (written
	 * by older versions) would crash {@code KeyMapping.setAll} with an IndexOutOfBoundsException. Sanitize anything that
	 * is not a valid keyboard scancode into an unbound key.
	 */
	@Override
	public void setKey(InputConstants.Key key) {
		super.setKey(isValidKey(key) ? key : InputConstants.UNKNOWN);
	}

	private static boolean isValidKey(InputConstants.Key key) {
		return key.getType() != InputConstants.Type.KEYBOARD || key.getValue() >= 0 && key.getValue() < SDL_KEYBOARD_KEY_COUNT;
	}

	public void tick() {
		if (isUnbound()) {
			return;
		}
		long time = Util.getMillis();
		if (isDown()) {
			if (state != State.LongPress && pressSince != -1 && time - pressSince > longPressMinMs) {
				state = State.LongPress;
				onLongPress();
			}
		} else if (state == State.WaitingForDoublePress && time - lastShortPress > DOUBLE_PRESS_INTERVAL_MS) {
			onShortPress();
			pressSince = -1;
			state = State.Idle;
		}
	}

	@Override
	public void setDown(boolean isDown) {
		// use Forge's event to make it work when there is a GUI open
		setDownWithResult(isDown);
	}

	public boolean setDownWithResult(boolean isDown) {
		// use Forge's event to make it work when there is a GUI open
		if (isDown() == isDown) {
			return false;
		}
		super.setDown(isDown);
		long time = Util.getMillis();
		boolean result = false;
		if (isDown) { // on key down
			if (state == State.WaitingForDoublePress && time - lastShortPress < DOUBLE_PRESS_INTERVAL_MS) { // double press
				lastShortPress = -1;
				result = onDoublePress();
				state = State.Idle;
			} else {
				pressSince = time;
				state = State.ShortPress;
				return false;
			}
		} else { // on key up
			if (state == State.ShortPress && time - pressSince < SHORT_PRESS_MAX_MS) {
				lastShortPress = time;
				if (hasDoublePress()) {
					state = State.WaitingForDoublePress;
				} else {
					result = onShortPress();
					state = State.Idle;
				}
			} else {
				state = State.Idle;
			}
		}
		pressSince = -1;
		return result;
	}

	protected boolean hasDoublePress() {
		return onDoublePress != null && (hasDoublePress == null || hasDoublePress.getAsBoolean());
	}

	protected boolean onShortPress() {
		if (onShortPress != null) {
			return onShortPress.getAsBoolean();
		}
		return false;
	}

	@SuppressWarnings("UnusedReturnValue")
	protected boolean onLongPress() {
		if (onLongPress != null) {
			return onLongPress.getAsBoolean();
		}
		return false;
	}

	protected boolean onDoublePress() {
		if (onDoublePress != null) {
			return onDoublePress.getAsBoolean();
		}
		return false;
	}

	public enum State {
		Idle, ShortPress, WaitingForDoublePress, LongPress
	}

	public static class Builder {
		private final String name;
		private final KeyMapping.Category category;
		private InputConstants.Type type = InputConstants.Type.KEYBOARD;
		// 26.3 uses SDL scancodes, so the unbound sentinel is InputConstants.UNKNOWN (0) instead of GLFW's -1.
		// A negative value here would make KeyMapping.setAll crash with an IndexOutOfBoundsException in
		// InputConstants.isKeyDown when the mouse is grabbed.
		private int keyCode = InputConstants.UNKNOWN.getValue();
		private @Nullable BooleanSupplier onShortPress;
		private @Nullable BooleanSupplier onLongPress;
		private @Nullable BooleanSupplier onDoublePress;
		private @Nullable BooleanSupplier hasDoublePress;
		private long longPressMinMs = LONG_PRESS_MIN_MS;

		public Builder(String name, KeyMapping.Category category) {
			this.name = name;
			this.category = category;
		}

		public Builder key(InputConstants.Key key) {
			this.type = key.getType();
			this.keyCode = key.getValue();
			return this;
		}

		public Builder onShortPress(BooleanSupplier onShortPress) {
			this.onShortPress = onShortPress;
			return this;
		}

		public Builder onLongPress(BooleanSupplier onLongPress) {
			this.onLongPress = onLongPress;
			return this;
		}

		public Builder onDoublePress(BooleanSupplier onDoublePress) {
			this.onDoublePress = onDoublePress;
			return this;
		}

		public Builder hasDoublePress(BooleanSupplier hasDoublePress) {
			this.hasDoublePress = hasDoublePress;
			return this;
		}

		public SmartKey build() {
			return new SmartKey(this);
		}

		public Builder longPressMinMs(long longPressMinMs) {
			this.longPressMinMs = longPressMinMs;
			return this;
		}
	}

	public static boolean hasControlDown() {
		if (ON_OSX) {
			return InputConstants.isKeyDown(InputConstants.KEY_LGUI) ||
					InputConstants.isKeyDown(InputConstants.KEY_RGUI);
		}
		return InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) ||
				InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
	}

	public static boolean hasShiftDown() {
		return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) ||
				InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
	}

	public static boolean hasAltDown() {
		return InputConstants.isKeyDown(InputConstants.KEY_LALT) ||
				InputConstants.isKeyDown(InputConstants.KEY_RALT);
	}
}
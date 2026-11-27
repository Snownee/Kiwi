package snownee.kiwi.command;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.ArrayDeque;
import java.util.Deque;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;

import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.server.Bootstrap;
import snownee.kiwi.customization.command.ExportBlocksCommand;
import snownee.kiwi.customization.command.ExportCreativeTabsCommand;

/**
 * Since 26.4 every command argument must be a {@link SerializableArgument.BrigadierWrapper}, otherwise the client throws
 * {@code UnsupportedOperationException: Invalid argument type} while converting the command tree.
 */
public class CommandTreeTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void kiwiCommandsUseSerializableArguments() {
		CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
		KiwiCommand.register(dispatcher);
		LiteralArgumentBuilder<CommandSourceStack> export = Commands.literal("export");
		ExportBlocksCommand.register(export);
		ExportCreativeTabsCommand.register(export);
		dispatcher.register(export);
		assertSerializableArguments(dispatcher.getRoot(), "");
	}

	private static void assertSerializableArguments(CommandNode<CommandSourceStack> root, String path) {
		Deque<CommandNode<CommandSourceStack>> queue = new ArrayDeque<>();
		Deque<String> paths = new ArrayDeque<>();
		queue.add(root);
		paths.add(path);
		while (!queue.isEmpty()) {
			CommandNode<CommandSourceStack> node = queue.poll();
			String nodePath = paths.poll();
			if (node instanceof ArgumentCommandNode<?, ?> argument) {
				assertInstanceOf(
						SerializableArgument.BrigadierWrapper.class,
						argument.getType(),
						() -> "Command argument '%s/%s' uses an argument type that cannot be serialized to the client"
								.formatted(nodePath, node.getName()));
			}
			for (CommandNode<CommandSourceStack> child : node.getChildren()) {
				queue.add(child);
				paths.add(nodePath + "/" + node.getName());
			}
		}
	}
}

package io.github.xieshzai233.routerlogistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.junit.jupiter.api.Test;

class TransferCommandsTest {
    @Test void registrationRequiresARecordUuidForEveryMutation() throws CommandSyntaxException {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        TransferCommands.register(new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL, null));
        var root = dispatcher.getRoot().getChild("mrmm");
        assertNotNull(root.getChild("status").getCommand());
        for (String action : List.of("confirm", "abandon", "archive")) {
            var node = root.getChild(action);
            assertNull(node.getCommand());
            var argument = assertInstanceOf(ArgumentCommandNode.class, node.getChild("id"));
            assertNotNull(argument.getCommand());
            var id = UUID.randomUUID();
            assertEquals(id, argument.getType().parse(new StringReader(id.toString())));
            assertThrows(CommandSyntaxException.class, () -> argument.getType().parse(new StringReader("all")));
        }
    }
}

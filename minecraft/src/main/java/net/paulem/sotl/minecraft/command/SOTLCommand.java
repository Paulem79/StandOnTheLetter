package net.paulem.sotl.minecraft.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.paulem.sotl.api.SOTLApi;
import net.paulem.sotl.minecraft.utils.McCompat;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;

/** {@code /sotl <start|stop|status> [dimension]}, for operators. */
public final class SOTLCommand {
    private static final String DIMENSION = "dimension";

    private SOTLCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, Supplier<SOTLApi<ServerLevel>> api) {
        // The permission methods changed between the supported versions: borrow the one of /gamemode, for operators
        CommandNode<CommandSourceStack> gamemode = dispatcher.getRoot().getChild("gamemode");
        Predicate<CommandSourceStack> operator = gamemode.getRequirement();

        dispatcher.register(Commands.literal("sotl")
                .requires(operator)
                .then(action("start", (source, world) -> {
                    if (world == null) {
                        api.get().start();
                    } else {
                        api.get().start(world);
                    }
                    reply(source, "StandOnTheLetter started in " + name(world));
                }))
                .then(action("stop", (source, world) -> {
                    if (world == null) {
                        api.get().stop();
                    } else {
                        api.get().stop(world);
                    }
                    reply(source, "StandOnTheLetter stopped in " + name(world));
                }))
                .then(action("status", (source, world) -> {
                    List<ServerLevel> worlds = world != null ? List.of(world)
                            : StreamSupport.stream(source.getServer().getAllLevels().spliterator(), false).toList();
                    for (ServerLevel target : worlds) {
                        reply(source, name(target) + ": " + (api.get().isRunning(target) ? "running" : "stopped")
                                + (api.get().isRoundInProgress(target) ? ", round in progress" : ""));
                    }
                })));
    }

    private interface Action {
        /** @param world {@code null} for every world */
        void run(CommandSourceStack source, ServerLevel world);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> action(String name, Action action) {
        return Commands.literal(name)
                .executes(context -> run(context, action, null))
                .then(Commands.argument(DIMENSION, McCompat.dimension())
                        .executes(context -> run(context, action, DimensionArgument.getDimension(context, DIMENSION))));
    }

    private static int run(CommandContext<CommandSourceStack> context, Action action, ServerLevel world)
            throws CommandSyntaxException {
        action.run(context.getSource(), world);
        return 1;
    }

    private static String name(ServerLevel world) {
        if (world == null) {
            return "every dimension";
        }
        // The id getter of ResourceKey was renamed in 1.21.11, its toString is "ResourceKey[registry / id]"
        String key = world.dimension().toString();
        return key.substring(key.lastIndexOf(' ') + 1, key.length() - 1);
    }

    private static void reply(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), true);
    }
}

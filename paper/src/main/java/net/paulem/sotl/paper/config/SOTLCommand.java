package net.paulem.sotl.paper.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.paulem.sotl.api.SOTLApi;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** {@code /sotl reload}, and {@code /sotl <start|stop|status> [world]}. */
public final class SOTLCommand implements TabExecutor {
    private static final String RELOAD_PERMISSION = "sotl.reload";
    private static final String CONTROL_PERMISSION = "sotl.control";

    private final PaperConfig config;
    private final SOTLApi<World> api;

    public SOTLCommand(PaperConfig config, SOTLApi<World> api) {
        this.config = config;
        this.api = api;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        if (args.length == 0 || args.length > 2) {
            return false;
        }

        String action = args[0].toLowerCase(Locale.ROOT);
        if (!List.of("reload", "start", "stop", "status").contains(action) || action.equals("reload") && args.length > 1) {
            return false;
        }

        if (!sender.hasPermission(action.equals("reload") ? RELOAD_PERMISSION : CONTROL_PERMISSION)) {
            reply(sender, "You do not have permission to do that", NamedTextColor.RED);
            return true;
        }

        if (action.equals("reload")) {
            if (config.load()) {
                reply(sender, "StandOnTheLetter configuration reloaded!", NamedTextColor.GREEN);
            } else {
                reply(sender, "Invalid config.yml", NamedTextColor.RED);
            }
            return true;
        }

        World world = null;
        if (args.length == 2) {
            world = Bukkit.getWorld(args[1]);
            if (world == null) {
                reply(sender, "Unknown world: " + args[1], NamedTextColor.RED);
                return true;
            }
        }
        String where = world == null ? "every world" : world.getName();

        switch (action) {
            case "start" -> {
                if (world == null) {
                    api.start();
                } else {
                    api.start(world);
                }
                reply(sender, "StandOnTheLetter started in " + where, NamedTextColor.GREEN);
            }
            case "stop" -> {
                if (world == null) {
                    api.stop();
                } else {
                    api.stop(world);
                }
                reply(sender, "StandOnTheLetter stopped in " + where, NamedTextColor.GREEN);
            }
            default -> {
                for (World target : world == null ? Bukkit.getWorlds() : List.of(world)) {
                    reply(sender, target.getName() + ": " + (api.isRunning(target) ? "running" : "stopped")
                            + (api.isRoundInProgress(target) ? ", round in progress" : ""), NamedTextColor.YELLOW);
                }
            }
        }
        return true;
    }

    private static void reply(CommandSender sender, String message, NamedTextColor color) {
        sender.sendMessage(Component.text(message, color));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        Stream<String> options = Stream.empty();
        if (args.length == 1) {
            options = Stream.concat(
                    sender.hasPermission(RELOAD_PERMISSION) ? Stream.of("reload") : Stream.empty(),
                    sender.hasPermission(CONTROL_PERMISSION) ? Stream.of("start", "stop", "status") : Stream.empty());
        } else if (args.length == 2 && !args[0].equalsIgnoreCase("reload") && sender.hasPermission(CONTROL_PERMISSION)) {
            options = Bukkit.getWorlds().stream().map(World::getName);
        }

        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}

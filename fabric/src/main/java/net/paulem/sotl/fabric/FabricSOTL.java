package net.paulem.sotl.fabric;

import eu.midnightdust.lib.config.MidnightConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.paulem.sotl.api.SOTLApi;
import net.paulem.sotl.api.SOTLListener;
import net.paulem.sotl.common.SOTL;
import net.paulem.sotl.common.SOTLSettings;
import net.paulem.sotl.common.wrapper.LoggerWrapper;
import net.paulem.sotl.common.language.Languages;
import net.paulem.sotl.minecraft.McBlocks;
import net.paulem.sotl.minecraft.command.SOTLCommand;
import net.paulem.sotl.minecraft.config.McConfig;
import net.paulem.sotl.minecraft.logger.McLoggerWrapper;
import net.paulem.sotl.minecraft.scheduler.McLetterChooseScheduler;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.StreamSupport;

public class FabricSOTL implements ModInitializer, SOTL<FabricSOTL> {
    public static final String MOD_ID = "sotl";

    private static FabricSOTL instance;
    private final LoggerWrapper loggerWrapper = new McLoggerWrapper(LoggerFactory.getLogger(MOD_ID));
    private Languages languages;
    private McLetterChooseScheduler letterChooseScheduler;
    /** Kept across servers, so mods register once */
    private static final List<SOTLListener<ServerLevel>> LISTENERS = new CopyOnWriteArrayList<>();

    @Override
    public void onInitialize() {
        instance = this;
        logger().info("Initializing SOTL");

        MidnightConfig.register(MOD_ID, McConfig.class);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                SOTLCommand.register(dispatcher, FabricSOTL::api));

        // Every mod has registered its blocks by then
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            languages = createLanguages();
            letterChooseScheduler = new McLetterChooseScheduler(languages, LISTENERS, loggerWrapper);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                languages.get(handler.getPlayer().clientInformation().language()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // "Reload" config when changes are made in game
            // Maybe updated too often ? Maybe but I don't think lol (yeah I'm talking to myself and SO WHAT, nobody will ever read my comments so that's okay ig)
            SOTLSettings.apply(McConfig.toConfig());
            if (letterChooseScheduler != null) {
                letterChooseScheduler.tick(server);
            }
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            logger().info("SOTL disabled!");
            languages.close();
            letterChooseScheduler = null;
        });
    }

    private Languages createLanguages() {
        // Minecraft be like, get get get get GEEET
        String minecraftVersion = FabricLoader.getInstance().getModContainer("minecraft")
                .orElseThrow().getMetadata().getVersion().getFriendlyString();
        return new Languages(
                StreamSupport.stream(BuiltInRegistries.BLOCK.spliterator(), false)
                        .filter(block -> block != Blocks.AIR)
                        .map(McBlocks::name)
                        .toList(),
                minecraftVersion,
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("lang"),
                locale -> FabricModTranslations.blockNames(locale, loggerWrapper),
                loggerWrapper
        );
    }

    /**
     * Entry point for other mods.
     *
     * @throws IllegalStateException if no server is running: it is available from {@code SERVER_STARTED} on
     */
    public static SOTLApi<ServerLevel> api() {
        if (instance == null || instance.letterChooseScheduler == null) {
            throw new IllegalStateException("SOTL is only available while a server is running");
        }
        return instance.letterChooseScheduler;
    }

    /** Can be called at any time, mod initialization included. */
    public static void addListener(SOTLListener<ServerLevel> listener) {
        LISTENERS.add(listener);
    }

    public static void removeListener(SOTLListener<ServerLevel> listener) {
        LISTENERS.remove(listener);
    }

    @Override
    public FabricSOTL get() {
        return this;
    }

    @Override
    public LoggerWrapper logger() {
        return loggerWrapper;
    }

    public static FabricSOTL getInstance() {
        return instance;
    }
}

package net.paulem.sotl.neoforge;

import eu.midnightdust.lib.config.MidnightConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.paulem.sotl.api.SOTLApi;
import net.paulem.sotl.api.SOTLListener;
import net.paulem.sotl.common.SOTL;
import net.paulem.sotl.common.SOTLSettings;
import net.paulem.sotl.common.language.Languages;
import net.paulem.sotl.common.wrapper.LoggerWrapper;
import net.paulem.sotl.minecraft.McBlocks;
import net.paulem.sotl.minecraft.command.SOTLCommand;
import net.paulem.sotl.minecraft.config.McConfig;
import net.paulem.sotl.minecraft.logger.McLoggerWrapper;
import net.paulem.sotl.minecraft.scheduler.McLetterChooseScheduler;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.StreamSupport;

@Mod(NeoForgeSOTL.MOD_ID)
public class NeoForgeSOTL implements SOTL<NeoForgeSOTL> {
    public static final String MOD_ID = "sotl";

    private static NeoForgeSOTL instance;
    private final LoggerWrapper loggerWrapper = new McLoggerWrapper(LoggerFactory.getLogger(MOD_ID));
    private Languages languages;
    private McLetterChooseScheduler letterChooseScheduler;
    /** Kept across servers, so mods register once */
    private static final List<SOTLListener<ServerLevel>> LISTENERS = new CopyOnWriteArrayList<>();

    public NeoForgeSOTL() {
        instance = this;
        logger().info("Initializing SOTL");

        MidnightConfig.register(MOD_ID, McConfig.class);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class,
                event -> SOTLCommand.register(event.getDispatcher(), NeoForgeSOTL::api));

        // Every mod has registered its blocks by then
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, event -> {
            languages = createLanguages();
            letterChooseScheduler = new McLetterChooseScheduler(languages, LISTENERS, loggerWrapper);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            // Through the parent class: 26.4 narrowed the return type of this event's getEntity
            PlayerEvent playerEvent = event;
            if (playerEvent.getEntity() instanceof ServerPlayer player) {
                languages.get(player.clientInformation().language());
            }
        });

        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            // "Reload" config when changes are made in game
            SOTLSettings.apply(McConfig.toConfig());
            if (letterChooseScheduler != null) {
                letterChooseScheduler.tick(event.getServer());
            }
        });

        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            logger().info("SOTL disabled!");
            languages.close();
            letterChooseScheduler = null;
        });
    }

    private Languages createLanguages() {
        String minecraftVersion = ModList.get().getModContainerById("minecraft")
                .orElseThrow().getModInfo().getVersion().toString();
        return new Languages(
                StreamSupport.stream(BuiltInRegistries.BLOCK.spliterator(), false)
                        .filter(block -> block != Blocks.AIR)
                        .map(McBlocks::name)
                        .toList(),
                minecraftVersion,
                FMLPaths.CONFIGDIR.get().resolve(MOD_ID).resolve("lang"),
                locale -> NeoForgeModTranslations.blockNames(locale, loggerWrapper),
                loggerWrapper
        );
    }

    /**
     * Entry point for other mods.
     *
     * @throws IllegalStateException if no server is running: it is available from {@code ServerStartedEvent} on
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
    public NeoForgeSOTL get() {
        return this;
    }

    @Override
    public LoggerWrapper logger() {
        return loggerWrapper;
    }

    public static NeoForgeSOTL getInstance() {
        return instance;
    }
}

package net.paulem.sotl.paper;

import net.paulem.sotl.common.SOTL;
import net.paulem.sotl.common.wrapper.LoggerWrapper;
import net.paulem.sotl.common.language.Languages;
import net.paulem.sotl.paper.config.PaperConfig;
import net.paulem.sotl.paper.config.ReloadCommand;
import net.paulem.sotl.paper.logger.PaperLoggerWrapper;
import net.paulem.sotl.paper.scheduler.PaperLetterChooseScheduler;
import net.paulem.sotl.paper.folia.FoliaLetterChooseScheduler;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

public class PaperSOTL extends JavaPlugin implements SOTL<PaperSOTL> {
    private static final int BSTATS_ID = 34663;

    private static PaperSOTL instance;
    private LoggerWrapper logger;
    private Languages languages;

    @Override
    public void onEnable() {
        instance = this;
        logger = new PaperLoggerWrapper(getLogger());

        logger().info("SOTL enabled!");

        PaperConfig config = new PaperConfig(this);
        config.load();
        Objects.requireNonNull(getCommand("sotl")).setExecutor(new ReloadCommand(config));

        initLanguages();
        Bukkit.getPluginManager().registerEvents(new LanguageListener(languages), this);
        Bukkit.getOnlinePlayers().forEach(player -> languages.get(player.locale().toString()));

        if (isFolia()) {
            FoliaLetterChooseScheduler scheduler = new FoliaLetterChooseScheduler(this, languages);
            Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, task -> scheduler.tick(), 1L, 1L);
        } else {
            Bukkit.getScheduler().runTaskTimer(this, new PaperLetterChooseScheduler(languages), 0L, 1L);
        }

        new Metrics(this, BSTATS_ID);

        super.onEnable();
    }

    private static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private void initLanguages() {
        languages = new Languages(
                Arrays.stream(Material.values())
                        .filter(m -> m.isBlock() && !m.isAir() && !m.isLegacy())
                        .map(PaperBlocks::name)
                        .toList(),
                Bukkit.getMinecraftVersion(),
                getDataFolder().toPath().resolve("lang"),
                locale -> Map.of(),
                logger
        );
    }

    @Override
    public void onDisable() {
        logger().info("SOTL disabled!");
        if (languages != null) {
            languages.close();
        }

        super.onDisable();
    }

    @Override
    public PaperSOTL get() {
        return instance;
    }

    @Override
    public LoggerWrapper logger() {
        return logger;
    }

    public static PaperSOTL getInstance() {
        return instance;
    }
}
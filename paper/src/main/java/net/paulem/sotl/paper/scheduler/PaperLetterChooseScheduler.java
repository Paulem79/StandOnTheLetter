package net.paulem.sotl.paper.scheduler;

import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.paulem.sotl.common.destruction.DestructionRunner;
import net.paulem.sotl.common.language.Languages;
import net.paulem.sotl.common.language.Round;
import net.paulem.sotl.common.wrapper.LoggerWrapper;
import net.paulem.sotl.common.scheduler.BlockSurvey;
import net.paulem.sotl.common.scheduler.LetterChooseScheduler;
import net.paulem.sotl.common.scheduler.LetterDisplay;
import net.paulem.sotl.common.scheduler.SurveyRegion;
import net.paulem.sotl.paper.PaperBlocks;
import net.paulem.sotl.paper.destruction.PaperDestructionContext;
import org.bukkit.Bukkit;
import org.bukkit.ChunkSnapshot;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

public class PaperLetterChooseScheduler extends LetterChooseScheduler<World, UUID> {

    public PaperLetterChooseScheduler(Languages languages, LoggerWrapper logger) {
        super(languages, new CopyOnWriteArrayList<>(), logger);
    }

    @Override
    protected Iterable<World> worlds() {
        return Bukkit.getWorlds();
    }

    @Override
    protected UUID worldKey(World world) {
        return world.getUID();
    }

    @Override
    protected long worldSeed(World world) {
        return world.getSeed();
    }

    @Override
    protected CompletableFuture<BlockSurvey> survey(World world) {
        BlockSurvey survey = new BlockSurvey();
        SurveyRegion region = new SurveyRegion(world.getMinHeight(), world.getMaxHeight() - 1);

        for (Player player : world.getPlayers()) {
            if (player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            survey.addPlayer(player.locale().toString());
            region.addPlayer(player.getLocation().getBlockX(), player.getLocation().getBlockY(), player.getLocation().getBlockZ());

            for (ItemStack stack : player.getInventory().getContents()) {
                if (stack != null && stack.getType().isBlock()) {
                    survey.addInventoryBlock(PaperBlocks.name(stack.getType()));
                }
            }
        }

        Map<Material, Integer> counts = new EnumMap<>(Material.class);
        region.forEach((chunkX, chunkZ, minY, maxY) -> {
            ChunkSnapshot snapshot = world.getChunkAt(chunkX, chunkZ).getChunkSnapshot(false, false, false);
            for (int y = minY; y <= maxY; y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        Material type = snapshot.getBlockType(x, y, z);
                        if (!type.isAir()) {
                            counts.merge(type, 1, Integer::sum);
                        }
                    }
                }
            }
        });
        counts.forEach((type, count) -> survey.addBlocks(PaperBlocks.name(type), count));

        return CompletableFuture.completedFuture(survey);
    }

    @Override
    protected DestructionRunner createDestruction(World world, Round round) {
        return DestructionRunner.of(new PaperDestructionContext(world, round));
    }

    private static final Duration TICK = Duration.ofMillis(50);

    @Override
    protected void showLetter(World world, Round round, LetterDisplay display) {
        boolean isFinal = display == LetterDisplay.FINAL;
        org.bukkit.Sound sound = isFinal ? org.bukkit.Sound.ENTITY_PLAYER_LEVELUP : org.bukkit.Sound.UI_BUTTON_CLICK;
        Title.Times times = Title.Times.times(Duration.ZERO, TICK.multipliedBy(70), TICK.multipliedBy(10));

        Function<Player, Title> title = player -> {
            String locale = player.locale().toString();
            Component subtitle = Component.text(display.subtitle(locale));
            if (isFinal) {
                subtitle = subtitle.color(NamedTextColor.GOLD);
            }
            return Title.title(Component.text(round.letter(locale).character()), subtitle, times);
        };

        NamespacedKey soundKey = Registry.SOUNDS.getKey(sound);
        send(world, title, soundKey == null ? null : Sound.sound().type(soundKey).build());
    }

    protected void send(World world, Function<Player, Title> title, Sound sound) {
        for (Player player : world.getPlayers()) {
            player.showTitle(title.apply(player));
        }
        if (sound != null) {
            world.playSound(sound);
        }
    }
}

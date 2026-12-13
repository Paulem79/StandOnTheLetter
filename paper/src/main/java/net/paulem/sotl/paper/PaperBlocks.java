package net.paulem.sotl.paper;

import net.paulem.sotl.common.language.BlockName;
import org.bukkit.Material;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PaperBlocks {
    private PaperBlocks() {
    }

    // Used from several region threads on Folia
    private static final Map<Material, BlockName> NAMES = new ConcurrentHashMap<>();

    public static BlockName name(Material material) {
        return NAMES.computeIfAbsent(material,
                m -> new BlockName(m.name().toLowerCase(Locale.ROOT), m.getBlockTranslationKey()));
    }
}

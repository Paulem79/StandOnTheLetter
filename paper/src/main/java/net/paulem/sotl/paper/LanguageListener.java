package net.paulem.sotl.paper;

import net.paulem.sotl.common.language.Languages;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLocaleChangeEvent;

/** Downloads languages ahead of the next round. */
record LanguageListener(Languages languages) implements Listener {
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        languages.get(event.getPlayer().locale().toString());
    }

    @EventHandler
    public void onLocaleChange(PlayerLocaleChangeEvent event) {
        languages.get(event.locale().toString());
    }
}

package gg.resona.ui.settings;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * One row of the settings menu: an icon (name/lore from lang {@code ui.settings.entry.<id>.name/.lore}) and a value
 * button. {@code on} decides the toggle art (null for value settings such as the chat channel or the volume);
 * {@code value} is the text shown on the value button; {@code click} receives (player, right-click).
 */
public record SettingEntry(String id, String model, Material fallback, Predicate<Player> available,
                           Function<Player, Boolean> on, Function<Player, Component> value,
                           BiConsumer<Player, Boolean> click) {

    public String nameKey() {
        return "ui.settings.entry." + id + ".name";
    }

    public String loreKey() {
        return "ui.settings.entry." + id + ".lore";
    }
}

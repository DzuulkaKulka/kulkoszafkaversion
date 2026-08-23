package xyz.kulka.gui;

import org.bukkit.Material;

import java.util.List;

public record GuiItemDefinition(
        String key,
        Material material,
        int slot,
        String name,
        List<String> lore,
        String action,
        Double price,
        Integer extendDays
) {
}

package xyz.kulka.cosmetic;

import org.bukkit.Color;
import org.bukkit.Material;

import java.util.List;

public record CosmeticItem(
        Material material,
        String name,
        String nameWithTime,
        boolean glow,
        int customModelData,
        Color color,
        String value,
        String hologram,
        List<String> lore
) {
}

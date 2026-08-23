package xyz.kulka.cosmetic;

import org.bukkit.Color;
import org.bukkit.Material;

public record CosmeticVisualItem(
        Material material,
        String textureValue,
        boolean glow,
        int customModelData,
        Color color
) {
}

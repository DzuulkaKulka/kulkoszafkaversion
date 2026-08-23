package xyz.kulka.cosmetic;

import java.util.List;

public record CosmeticDefinition(
        String id,
        String name,
        String itemName,
        String prefix,
        String skullTexture,
        CosmeticItem item,
        CostumeArmor costumeArmor,
        List<BonusDefinition> bonuses,
        List<String> effects,
        List<String> permissions
) {
}

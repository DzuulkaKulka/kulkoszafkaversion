package xyz.kulka.equipment;

import xyz.kulka.cosmetic.CosmeticDefinition;
import xyz.kulka.util.DurationParser;

public record ActiveCosmetic(CosmeticKind kind, CosmeticDefinition definition, long expiresAt) {

    public boolean isExpired(long now) {
        if (isInfinite()) {
            return false;
        }
        return this.expiresAt <= now;
    }

    public boolean isInfinite() {
        return DurationParser.isInfinite(this.expiresAt);
    }
}

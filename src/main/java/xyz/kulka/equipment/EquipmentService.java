package xyz.kulka.equipment;

import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusDefinition;
import xyz.kulka.cosmetic.BonusType;
import xyz.kulka.cosmetic.CosmeticDefinition;
import xyz.kulka.registry.CosmeticRegistry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public final class EquipmentService {

    private static final String HEALTH_MODIFIER_NAME = "kulko_szafka_health";
    private static final Attribute MAX_HEALTH_ATTRIBUTE = resolveMaxHealthAttribute();

    private final NamespacedKey activePetKey;
    private final NamespacedKey activePetExpiryKey;
    private final NamespacedKey activeCostumeKey;
    private final NamespacedKey activeCostumeExpiryKey;
    private final CosmeticRegistry cosmeticRegistry;

    public EquipmentService(KulkoSzafka plugin, CosmeticRegistry cosmeticRegistry) {
        this.cosmeticRegistry = cosmeticRegistry;
        this.activePetKey = new NamespacedKey(plugin, "active_pet");
        this.activePetExpiryKey = new NamespacedKey(plugin, "active_pet_expiry");
        this.activeCostumeKey = new NamespacedKey(plugin, "active_costume");
        this.activeCostumeExpiryKey = new NamespacedKey(plugin, "active_costume_expiry");
    }

    public void equip(Player player, CosmeticKind kind, CosmeticDefinition definition, long expiresAt) {
        PersistentDataContainer container = player.getPersistentDataContainer();
        if (kind == CosmeticKind.PET) {
            container.set(this.activePetKey, PersistentDataType.STRING, definition.id());
            container.set(this.activePetExpiryKey, PersistentDataType.LONG, expiresAt);
        } else {
            container.set(this.activeCostumeKey, PersistentDataType.STRING, definition.id());
            container.set(this.activeCostumeExpiryKey, PersistentDataType.LONG, expiresAt);
        }
        refresh(player);
    }

    public List<ActiveCosmetic> getActive(Player player) {
        long now = System.currentTimeMillis();
        List<ActiveCosmetic> cosmetics = new ArrayList<>();
        readActive(player, CosmeticKind.PET).filter(active -> !active.isExpired(now)).ifPresent(cosmetics::add);
        readActive(player, CosmeticKind.COSTUME).filter(active -> !active.isExpired(now)).ifPresent(cosmetics::add);
        return cosmetics;
    }

    public Optional<ActiveCosmetic> getActive(Player player, CosmeticKind kind) {
        long now = System.currentTimeMillis();
        Optional<ActiveCosmetic> active = readActive(player, kind);
        if (active.isPresent() && active.get().isExpired(now)) {
            clearIfExpired(player, kind, now);
            return Optional.empty();
        }
        return active;
    }

    public Optional<ActiveCosmetic> unequip(Player player, CosmeticKind kind) {
        Optional<ActiveCosmetic> active = getActive(player, kind);
        if (active.isEmpty()) {
            return Optional.empty();
        }

        PersistentDataContainer container = player.getPersistentDataContainer();
        if (kind == CosmeticKind.PET) {
            container.remove(this.activePetKey);
            container.remove(this.activePetExpiryKey);
        } else {
            container.remove(this.activeCostumeKey);
            container.remove(this.activeCostumeExpiryKey);
        }
        refresh(player);
        return active;
    }

    public Optional<ActiveCosmetic> extend(Player player, CosmeticKind kind, long extensionMillis) {
        Optional<ActiveCosmetic> active = getActive(player, kind);
        if (active.isEmpty() || active.get().isInfinite() || extensionMillis <= 0L) {
            return Optional.empty();
        }

        long now = System.currentTimeMillis();
        long baseTime = Math.max(now, active.get().expiresAt());
        long extendedUntil = baseTime + extensionMillis;
        equip(player, kind, active.get().definition(), extendedUntil);
        return Optional.of(new ActiveCosmetic(kind, active.get().definition(), extendedUntil));
    }

    public Collection<BonusDefinition> getBonuses(Player player) {
        List<BonusDefinition> bonuses = new ArrayList<>();
        for (ActiveCosmetic active : getActive(player)) {
            bonuses.addAll(active.definition().bonuses());
        }
        return bonuses;
    }

    public void refresh(Player player) {
        clearExpired(player);
        updateHealth(player);
    }

    public double getTotalBonus(Player player, BonusType type) {
        return getBonuses(player).stream()
                .filter(bonus -> bonus.type() == type)
                .mapToDouble(BonusDefinition::value)
                .sum();
    }

    private void clearExpired(Player player) {
        long now = System.currentTimeMillis();
        clearIfExpired(player, CosmeticKind.PET, now);
        clearIfExpired(player, CosmeticKind.COSTUME, now);
    }

    private void clearIfExpired(Player player, CosmeticKind kind, long now) {
        Optional<ActiveCosmetic> active = readActive(player, kind);
        if (active.isPresent() && active.get().isExpired(now)) {
            PersistentDataContainer container = player.getPersistentDataContainer();
            if (kind == CosmeticKind.PET) {
                container.remove(this.activePetKey);
                container.remove(this.activePetExpiryKey);
            } else {
                container.remove(this.activeCostumeKey);
                container.remove(this.activeCostumeExpiryKey);
            }
        }
    }

    private Optional<ActiveCosmetic> readActive(Player player, CosmeticKind kind) {
        PersistentDataContainer container = player.getPersistentDataContainer();
        String id;
        Long expiresAt;

        if (kind == CosmeticKind.PET) {
            id = container.get(this.activePetKey, PersistentDataType.STRING);
            expiresAt = container.get(this.activePetExpiryKey, PersistentDataType.LONG);
        } else {
            id = container.get(this.activeCostumeKey, PersistentDataType.STRING);
            expiresAt = container.get(this.activeCostumeExpiryKey, PersistentDataType.LONG);
        }

        if (id == null || expiresAt == null) {
            return Optional.empty();
        }

        CosmeticDefinition definition = this.cosmeticRegistry.find(kind, id);
        if (definition == null) {
            return Optional.empty();
        }

        return Optional.of(new ActiveCosmetic(kind, definition, expiresAt));
    }

    private void updateHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(MAX_HEALTH_ATTRIBUTE);
        if (attribute == null) {
            return;
        }

        attribute.getModifiers().stream()
                .filter(modifier -> HEALTH_MODIFIER_NAME.equals(modifier.getName()))
                .toList()
                .forEach(attribute::removeModifier);

        double extraHearts = getTotalBonus(player, BonusType.HEALTH_BOOST);
        if (extraHearts <= 0.0D) {
            if (player.getHealth() > attribute.getValue()) {
                player.setHealth(attribute.getValue());
            }
            return;
        }

        AttributeModifier modifier = new AttributeModifier(
                NamespacedKey.minecraft(HEALTH_MODIFIER_NAME),
                extraHearts * 2.0D,
                AttributeModifier.Operation.ADD_NUMBER
        );
        attribute.addModifier(modifier);
        if (player.getHealth() > attribute.getValue()) {
            player.setHealth(attribute.getValue());
        }
    }

    private static Attribute resolveMaxHealthAttribute() {
        try {
            return (Attribute) Attribute.class.getField("MAX_HEALTH").get(null);
        } catch (ReflectiveOperationException ignored) {
            try {
                return (Attribute) Attribute.class.getField("GENERIC_MAX_HEALTH").get(null);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Nie znaleziono atrybutu zdrowia.", exception);
            }
        }
    }
}

package xyz.kulka.service;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.config.ConfigManager;
import xyz.kulka.cosmetic.CosmeticDefinition;
import xyz.kulka.cosmetic.CosmeticItem;
import xyz.kulka.equipment.CosmeticKind;
import xyz.kulka.registry.CosmeticRegistry;
import xyz.kulka.util.DurationParser;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class CosmeticItemService {

    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withLocale(Locale.forLanguageTag("pl-PL"));

    private final NamespacedKey kindKey;
    private final NamespacedKey cosmeticIdKey;
    private final NamespacedKey durationKey;
    private final NamespacedKey expiryKey;
    private final NamespacedKey tokenKey;
    private final ConfigManager configManager;
    private final CosmeticRegistry cosmeticRegistry;

    public CosmeticItemService(KulkoSzafka plugin, ConfigManager configManager, CosmeticRegistry cosmeticRegistry) {
        this.configManager = configManager;
        this.cosmeticRegistry = cosmeticRegistry;
        this.kindKey = new NamespacedKey(plugin, "cosmetic_kind");
        this.cosmeticIdKey = new NamespacedKey(plugin, "cosmetic_id");
        this.durationKey = new NamespacedKey(plugin, "cosmetic_duration");
        this.expiryKey = new NamespacedKey(plugin, "cosmetic_expiry");
        this.tokenKey = new NamespacedKey(plugin, "cosmetic_token");
    }

    public ItemStack create(CosmeticKind kind, CosmeticDefinition definition, long durationMillis) {
        return buildItem(kind, definition, durationMillis, null, true, generateRandomToken());
    }

    public ItemStack createActivated(CosmeticKind kind, CosmeticDefinition definition, long expiresAt) {
        return buildItem(kind, definition, 0L, expiresAt, false, buildStableToken(definition.id(), expiresAt));
    }

    public ItemStack createDisplayItem(CosmeticKind kind, CosmeticDefinition definition, long expiresAt) {
        return buildItem(kind, definition, 0L, expiresAt, false, buildStableToken(definition.id(), expiresAt));
    }

    public CosmeticItemData read(ItemStack itemStack) {
        ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return null;
        }

        PersistentDataContainer container = meta.getPersistentDataContainer();
        String rawKind = container.get(this.kindKey, PersistentDataType.STRING);
        String cosmeticId = container.get(this.cosmeticIdKey, PersistentDataType.STRING);
        Long durationMillis = container.get(this.durationKey, PersistentDataType.LONG);
        Long expiresAt = container.get(this.expiryKey, PersistentDataType.LONG);
        String token = container.get(this.tokenKey, PersistentDataType.STRING);
        if (rawKind == null || cosmeticId == null || (durationMillis == null && expiresAt == null)) {
            return null;
        }

        CosmeticKind kind = CosmeticKind.valueOf(rawKind);
        CosmeticDefinition definition = this.cosmeticRegistry.find(kind, cosmeticId);
        if (definition == null) {
            return null;
        }

        return new CosmeticItemData(kind, definition, durationMillis, expiresAt, token);
    }

    public String formatExpiry(long expiresAt) {
        if (DurationParser.isInfinite(expiresAt)) {
            return "NA ZAWSZE";
        }
        return EXPIRY_FORMAT.format(Instant.ofEpochMilli(expiresAt).atZone(ZoneId.systemDefault()));
    }

    public NamespacedKey cosmeticIdKey() {
        return this.cosmeticIdKey;
    }

    private ItemStack buildItem(CosmeticKind kind, CosmeticDefinition definition, long durationMillis, Long expiresAt, boolean freshItem, String token) {
        CosmeticItem cosmeticItem = definition.item();
        ItemStack itemStack = new ItemStack(cosmeticItem.material() == null ? Material.STONE : cosmeticItem.material());
        ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return itemStack;
        }

        long previewMillis = isInfinite(freshItem ? durationMillis : expiresAt)
                ? DurationParser.INFINITE_DURATION
                : freshItem
                ? durationMillis
                : Math.max(60_000L, expiresAt - System.currentTimeMillis());
        meta.setDisplayName(colorize(definition.itemName().replace("{time}", formatDuration(previewMillis))));

        List<String> lore = new ArrayList<>(cosmeticItem.lore());
        if (!freshItem && expiresAt != null) {
            lore.addAll(loadAdditionalLore(kind));
        }
        meta.setLore(lore.stream()
                .map(line -> colorize(line
                        .replace("{expiry_date}", expiresAt == null ? "" : formatExpiry(expiresAt))
                        .replace("{token}", token == null ? "" : token)))
                .toList());

        if (cosmeticItem.customModelData() > 0) {
            meta.setCustomModelData(cosmeticItem.customModelData());
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (cosmeticItem.glow()) {
            meta.setEnchantmentGlintOverride(true);
        }

        if (meta instanceof LeatherArmorMeta leatherArmorMeta && cosmeticItem.color() != null) {
            leatherArmorMeta.setColor(cosmeticItem.color());
        }

        if (meta instanceof SkullMeta skullMeta && !definition.skullTexture().isBlank()) {
            PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
            profile.setProperty(new ProfileProperty("textures", definition.skullTexture()));
            skullMeta.setPlayerProfile(profile);
        }

        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(this.kindKey, PersistentDataType.STRING, kind.name());
        container.set(this.cosmeticIdKey, PersistentDataType.STRING, definition.id());
        container.set(this.tokenKey, PersistentDataType.STRING, token);
        if (freshItem) {
            container.set(this.durationKey, PersistentDataType.LONG, durationMillis);
            container.remove(this.expiryKey);
        } else {
            container.set(this.expiryKey, PersistentDataType.LONG, expiresAt);
            container.remove(this.durationKey);
        }

        itemStack.setItemMeta(meta);
        return itemStack;
    }

    private List<String> loadAdditionalLore(CosmeticKind kind) {
        YamlConfiguration configuration = this.configManager.load("config.yml").configuration();
        String path = kind == CosmeticKind.PET ? "additionalLore.pets" : "additionalLore.costumes";
        return configuration.getStringList(path);
    }

    private String formatDuration(long millis) {
        if (isInfinite(millis)) {
            return "NA ZAWSZE";
        }
        long totalMinutes = Math.max(1L, millis / 60_000L);
        long days = totalMinutes / (24L * 60L);
        long hours = (totalMinutes % (24L * 60L)) / 60L;
        long minutes = totalMinutes % 60L;
        if (days > 0L) {
            return days + "d";
        }
        if (hours > 0L) {
            return hours + "h";
        }
        return minutes + "m";
    }

    private String generateRandomToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private String buildStableToken(String id, long expiresAt) {
        int hash = Math.abs((id + ":" + expiresAt).hashCode());
        return Integer.toHexString(hash).toUpperCase(Locale.ROOT);
    }

    private String colorize(String text) {
        return text.replace('&', '\u00A7');
    }

    private boolean isInfinite(Long value) {
        return value != null && DurationParser.isInfinite(value);
    }

    public record CosmeticItemData(CosmeticKind kind, CosmeticDefinition definition, Long durationMillis, Long expiresAt, String token) {

        public boolean activated() {
            return this.expiresAt != null;
        }

        public boolean infinite() {
            return DurationParser.isInfinite(this.expiresAt != null ? this.expiresAt : this.durationMillis == null ? 0L : this.durationMillis);
        }
    }
}

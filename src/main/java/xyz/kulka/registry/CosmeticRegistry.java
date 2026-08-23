package xyz.kulka.registry;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusDefinition;
import xyz.kulka.cosmetic.BonusType;
import xyz.kulka.cosmetic.CosmeticDefinition;
import xyz.kulka.cosmetic.CosmeticItem;
import xyz.kulka.cosmetic.CosmeticVisualItem;
import xyz.kulka.cosmetic.CostumeArmor;
import xyz.kulka.equipment.CosmeticKind;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class CosmeticRegistry {

    private final File dataFolder;
    private final Map<String, CosmeticDefinition> costumes = new LinkedHashMap<>();
    private final Map<String, CosmeticDefinition> pets = new LinkedHashMap<>();

    public CosmeticRegistry(KulkoSzafka plugin, xyz.kulka.config.ConfigManager configManager) {
        this.dataFolder = plugin.getDataFolder();
    }

    public void reload() {
        this.costumes.clear();
        this.pets.clear();
        loadCostumesDirectory();
        loadPetsDirectory();
    }

    public Collection<CosmeticDefinition> getCostumes() {
        return this.costumes.values();
    }

    public Collection<CosmeticDefinition> getPets() {
        return this.pets.values();
    }

    public CosmeticDefinition find(CosmeticKind kind, String id) {
        return (kind == CosmeticKind.PET ? this.pets : this.costumes).get(id.toLowerCase(Locale.ROOT));
    }

    public List<String> getIds(CosmeticKind kind) {
        return (kind == CosmeticKind.PET ? this.pets : this.costumes).keySet().stream().collect(Collectors.toList());
    }

    private void loadCostumesDirectory() {
        File directory = new File(this.dataFolder, "costumes");
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null || files.length == 0) {
            return;
        }

        for (File file : files) {
            YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
            for (ConfigurationSection section : findDefinitionSections(configuration, "costume")) {
                CosmeticDefinition definition = parseDefinition(section, true);
                if (definition != null) {
                    this.costumes.put(definition.id().toLowerCase(Locale.ROOT), definition);
                }
            }
        }
    }

    private void loadPetsDirectory() {
        File directory = new File(this.dataFolder, "pets");
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null || files.length == 0) {
            return;
        }

        for (File file : files) {
            YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
            for (ConfigurationSection section : findDefinitionSections(configuration, "pet")) {
                CosmeticDefinition definition = parseDefinition(section, false);
                if (definition != null) {
                    this.pets.put(definition.id().toLowerCase(Locale.ROOT), definition);
                }
            }
        }
    }

    private CosmeticDefinition parseDefinition(ConfigurationSection section, boolean costume) {
        ConfigurationSection itemSection = section.getConfigurationSection("item");
        if (itemSection == null) {
            return null;
        }

        ParsedMaterial parsedItemMaterial = parseMaterial(itemSection.getString("material", "STONE"));
        Color color = firstNonNull(
                parseColor(itemSection.getString("color", "")),
                parsedItemMaterial.color()
        );
        String id = section.getString("id", section.getName());
        String itemName = firstNonBlank(
                itemSection.getString("nameWithTime"),
                section.getString("itemName"),
                itemSection.getString("name"),
                id
        );
        String skullTexture = firstNonBlank(
                itemSection.getString("value"),
                section.getString("skullTexture"),
                ""
        );
        String prefix = firstNonBlank(
                itemSection.getString("hologram"),
                section.getString("prefix"),
                ""
        );
        CosmeticItem item = new CosmeticItem(
                parsedItemMaterial.material(),
                itemSection.getString("name", ""),
                itemName,
                itemSection.getBoolean("glow"),
                itemSection.getInt("customModelData", 0),
                color,
                skullTexture,
                prefix,
                itemSection.getStringList("lore")
        );

        CostumeArmor costumeArmor = costume ? parseCostumeArmor(section, item, skullTexture) : null;
        List<BonusDefinition> bonuses = parseBonuses(section);

        return new CosmeticDefinition(
                id,
                section.getString("name", id),
                itemName,
                prefix,
                skullTexture,
                item,
                costumeArmor,
                bonuses,
                section.getStringList("effects"),
                section.getStringList("permissions")
        );
    }

    private List<ConfigurationSection> findDefinitionSections(YamlConfiguration configuration, String legacyRootKey) {
        List<ConfigurationSection> sections = new ArrayList<>();
        ConfigurationSection legacyRoot = configuration.getConfigurationSection(legacyRootKey);
        if (legacyRoot != null) {
            for (String key : legacyRoot.getKeys(false)) {
                ConfigurationSection section = legacyRoot.getConfigurationSection(key);
                if (section != null) {
                    sections.add(section);
                }
            }
            return sections;
        }

        for (String key : configuration.getKeys(false)) {
            ConfigurationSection section = configuration.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            if (section.contains("item") || section.contains("id")) {
                sections.add(section);
            }
        }
        return sections;
    }

    private List<BonusDefinition> parseBonuses(ConfigurationSection section) {
        ConfigurationSection powersSection = section.getConfigurationSection("powers");
        if (powersSection != null) {
            List<BonusDefinition> bonuses = new ArrayList<>();
            for (String key : powersSection.getKeys(false)) {
                BonusType type = parseBonusType(key);
                if (type == null) {
                    continue;
                }

                Object rawValue = powersSection.get(key);
                if (rawValue instanceof Number number) {
                    bonuses.add(new BonusDefinition(type, number.doubleValue()));
                    continue;
                }

                ConfigurationSection powerSection = powersSection.getConfigurationSection(key);
                if (powerSection == null || !powerSection.getBoolean("enabled", true)) {
                    continue;
                }

                Map<String, Object> settings = new HashMap<>(powerSection.getValues(false));
                double value = powerSection.getDouble("value", 1.0D);
                bonuses.add(new BonusDefinition(type, value, settings));
            }
            return bonuses;
        }

        List<BonusDefinition> bonuses = new ArrayList<>();
        for (Map<?, ?> bonusMap : section.getMapList("bonuses")) {
            Object type = bonusMap.get("type");
            Object value = bonusMap.get("value");
            if (!(type instanceof String typeName) || !(value instanceof Number number)) {
                continue;
            }
            BonusType bonusType = parseBonusType(typeName);
            if (bonusType != null) {
                bonuses.add(new BonusDefinition(bonusType, number.doubleValue()));
            }
        }
        return bonuses;
    }

    private CostumeArmor parseCostumeArmor(ConfigurationSection section, CosmeticItem item, String skullTexture) {
        ConfigurationSection armorSection = section.getConfigurationSection("costumeArmor");
        if (armorSection == null) {
            Color fallbackColor = item.color();
            return new CostumeArmor(
                    new CosmeticVisualItem(Material.PLAYER_HEAD, skullTexture, false, 0, null),
                    new CosmeticVisualItem(Material.LEATHER_CHESTPLATE, null, item.glow(), item.customModelData(), fallbackColor),
                    new CosmeticVisualItem(Material.LEATHER_LEGGINGS, null, item.glow(), item.customModelData(), fallbackColor),
                    new CosmeticVisualItem(Material.LEATHER_BOOTS, null, item.glow(), item.customModelData(), fallbackColor)
            );
        }

        return new CostumeArmor(
                parseVisualItem(armorSection.getConfigurationSection("helmet"), Material.PLAYER_HEAD, skullTexture, null),
                parseVisualItem(armorSection.getConfigurationSection("chestplate"), Material.LEATHER_CHESTPLATE, null, item.color()),
                parseVisualItem(armorSection.getConfigurationSection("leggings"), Material.LEATHER_LEGGINGS, null, item.color()),
                parseVisualItem(armorSection.getConfigurationSection("boots"), Material.LEATHER_BOOTS, null, item.color())
        );
    }

    private CosmeticVisualItem parseVisualItem(ConfigurationSection section, Material fallbackMaterial, String fallbackTexture, Color fallbackColor) {
        if (section == null) {
            return new CosmeticVisualItem(fallbackMaterial, fallbackTexture, false, 0, fallbackColor);
        }

        ParsedMaterial parsedMaterial = parseMaterial(section.getString("material", fallbackMaterial.name()));
        return new CosmeticVisualItem(
                parsedMaterial.material(),
                firstNonBlank(section.getString("value"), fallbackTexture),
                section.getBoolean("glow", false),
                section.getInt("customModelData", 0),
                firstNonNull(parseColor(section.getString("color", "")), parsedMaterial.color(), fallbackColor)
        );
    }

    private BonusType parseBonusType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }

        String normalized = raw.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        for (BonusType value : BonusType.values()) {
            String candidate = value.name().replace("_", "");
            if (candidate.equalsIgnoreCase(normalized)) {
                return value;
            }
        }
        return null;
    }

    private Color parseColor(String hex) {
        if (hex == null || hex.isBlank() || hex.equalsIgnoreCase("null")) {
            return null;
        }

        String sanitized = hex.replace("#", "");
        if (sanitized.length() != 6) {
            return null;
        }

        try {
            return Color.fromRGB(Integer.parseInt(sanitized, 16));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private ParsedMaterial parseMaterial(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ParsedMaterial(Material.STONE, null);
        }

        String[] split = raw.split(":", 2);
        Material material = Material.matchMaterial(split[0].trim());
        if (material == null) {
            material = Material.STONE;
        }

        Color color = split.length == 2 ? parseColor(split[1].trim()) : null;
        return new ParsedMaterial(material, color);
    }

    @SafeVarargs
    private final <T> T firstNonNull(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private record ParsedMaterial(Material material, Color color) {
    }
}

package xyz.kulka.service;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusDefinition;
import xyz.kulka.config.ConfigManager;
import xyz.kulka.cosmetic.BonusType;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class CosmeticPowerService {

    public enum DoubleDropCategory {
        RAW_RESOURCES,
        FARM_DROPS,
        FISHING_LOOT
    }

    private final KulkoSzafka plugin;
    private final Set<PotionEffectType> removableNegativeEffects = new LinkedHashSet<>();
    private final Map<DoubleDropCategory, Set<Material>> doubleDropSettings = new EnumMap<>(DoubleDropCategory.class);
    private double vampireKissHealPercent;
    private double moneyRobMaxAmount;
    private int opponentMarkDurationSeconds;
    private double opponentMarkDamageBonusPercent;
    private int opponentMarkCooldownSeconds;
    private int infectionDurationSeconds;
    private double infectionDamageBonusPercent;
    private int infectionCooldownSeconds;
    private int mirrorPainRequiredSneaks;
    private int mirrorPainActivationWindowSeconds;
    private int mirrorPainActiveDurationSeconds;
    private int mirrorPainCooldownSeconds;
    private int doubleJumpCooldownSeconds;
    private int totemStrengthDurationSeconds;
    private int santaSnowTickInterval;
    private int santaSnowDurationTicks;
    private final Set<Material> santaSnowBlockedReplaceMaterials = EnumSet.noneOf(Material.class);

    public CosmeticPowerService(KulkoSzafka plugin, ConfigManager configManager) {
        this.plugin = plugin;
        load(configManager);
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 20L);
    }

    public void reload(ConfigManager configManager) {
        load(configManager);
    }

    public void clearNegativeEffects(Player player) {
        if (this.plugin.getEquipmentService().getTotalBonus(player, BonusType.LESS_NEGATIVE_EFFECTS) <= 0.0D) {
            return;
        }

        Set<PotionEffectType> managedEffects = getManagedEffects(player);
        for (PotionEffect effect : player.getActivePotionEffects()) {
            PotionEffectType type = effect.getType();
            if (this.removableNegativeEffects.contains(type) && !managedEffects.contains(type)) {
                player.removePotionEffect(type);
            }
        }
    }

    public void refreshPotionEffects(Player player) {
        applyBonusPotionEffects(player);
        for (ManagedEffect managedEffect : parseManagedEffects(player)) {
            PotionEffect current = player.getPotionEffect(managedEffect.type());
            if (current == null || current.getAmplifier() != managedEffect.amplifier() || current.getDuration() <= 30) {
                player.addPotionEffect(new PotionEffect(managedEffect.type(), 40, managedEffect.amplifier(), false, false, true));
            }
        }
    }

    public boolean isDoubleDropMaterialConfigured(DoubleDropCategory category, Material material) {
        return this.doubleDropSettings.getOrDefault(category, Set.of()).contains(material);
    }

    public double getVampireKissHealPercent() {
        return this.vampireKissHealPercent;
    }

    public double getVampireKissHealPercent(Player player) {
        return getConfiguredDouble(player, BonusType.VAMPIRE_KISS, "healPercent", this.vampireKissHealPercent);
    }

    public double getMoneyRobMaxAmount() {
        return this.moneyRobMaxAmount;
    }

    public double getMoneyRobMaxAmount(Player player) {
        return getConfiguredDouble(player, BonusType.MONEY_ROB, "maxAmount", this.moneyRobMaxAmount);
    }

    public int getOpponentMarkDurationSeconds() {
        return this.opponentMarkDurationSeconds;
    }

    public int getOpponentMarkDurationSeconds(Player player) {
        return getConfiguredInt(player, BonusType.OPPONENT_MARK, "durationSeconds", this.opponentMarkDurationSeconds);
    }

    public double getOpponentMarkDamageBonusPercent() {
        return this.opponentMarkDamageBonusPercent;
    }

    public double getOpponentMarkDamageBonusPercent(Player player) {
        return getConfiguredDouble(player, BonusType.OPPONENT_MARK, "damageBonusPercent", this.opponentMarkDamageBonusPercent);
    }

    public int getOpponentMarkCooldownSeconds() {
        return this.opponentMarkCooldownSeconds;
    }

    public int getOpponentMarkCooldownSeconds(Player player) {
        return getConfiguredInt(player, BonusType.OPPONENT_MARK, "cooldownSeconds", this.opponentMarkCooldownSeconds);
    }

    public int getInfectionDurationSeconds() {
        return this.infectionDurationSeconds;
    }

    public int getInfectionDurationSeconds(Player player) {
        return getConfiguredInt(player, BonusType.INFECTION, "durationSeconds", this.infectionDurationSeconds);
    }

    public double getInfectionDamageBonusPercent() {
        return this.infectionDamageBonusPercent;
    }

    public double getInfectionDamageBonusPercent(Player player) {
        return getConfiguredDouble(player, BonusType.INFECTION, "damageBonusPercent", this.infectionDamageBonusPercent);
    }

    public int getInfectionCooldownSeconds() {
        return this.infectionCooldownSeconds;
    }

    public int getInfectionCooldownSeconds(Player player) {
        return getConfiguredInt(player, BonusType.INFECTION, "cooldownSeconds", this.infectionCooldownSeconds);
    }

    public int getMirrorPainRequiredSneaks() {
        return this.mirrorPainRequiredSneaks;
    }

    public int getMirrorPainRequiredSneaks(Player player) {
        return getConfiguredInt(player, BonusType.MIRROR_PAIN, "requiredSneaks", this.mirrorPainRequiredSneaks);
    }

    public int getMirrorPainActivationWindowSeconds() {
        return this.mirrorPainActivationWindowSeconds;
    }

    public int getMirrorPainActivationWindowSeconds(Player player) {
        return getConfiguredInt(player, BonusType.MIRROR_PAIN, "activationWindowSeconds", this.mirrorPainActivationWindowSeconds);
    }

    public int getMirrorPainActiveDurationSeconds() {
        return this.mirrorPainActiveDurationSeconds;
    }

    public int getMirrorPainActiveDurationSeconds(Player player) {
        return getConfiguredInt(player, BonusType.MIRROR_PAIN, "activeDurationSeconds", this.mirrorPainActiveDurationSeconds);
    }

    public int getMirrorPainCooldownSeconds() {
        return this.mirrorPainCooldownSeconds;
    }

    public int getMirrorPainCooldownSeconds(Player player) {
        return getConfiguredInt(player, BonusType.MIRROR_PAIN, "cooldownSeconds", this.mirrorPainCooldownSeconds);
    }

    public double getMirrorPainReflectDamage(Player player) {
        Optional<BonusDefinition> bonus = findConfiguredBonus(player, BonusType.MIRROR_PAIN);
        if (bonus.isEmpty()) {
            return 1.0D;
        }
        if (bonus.get().has("reflectDamage")) {
            return bonus.get().getDouble("reflectDamage", 1.0D);
        }
        if (bonus.get().has("reflectDamagePercent")) {
            return Math.max(0.0D, bonus.get().getDouble("reflectDamagePercent", 100.0D) / 100.0D);
        }
        return 1.0D;
    }

    public double getMirrorPainReflectKnockbackMultiplier(Player player) {
        return Math.max(0.0D, getConfiguredDouble(player, BonusType.MIRROR_PAIN, "reflectKnockbackMultiplier", 1.0D));
    }

    public int getDoubleJumpCooldownSeconds() {
        return this.doubleJumpCooldownSeconds;
    }

    public int getDoubleJumpCooldownSeconds(Player player) {
        return getConfiguredInt(player, BonusType.DOUBLE_JUMP, "cooldownSeconds", this.doubleJumpCooldownSeconds);
    }

    public int getTotemStrengthDurationSeconds() {
        return this.totemStrengthDurationSeconds;
    }

    public int getTotemStrengthDurationSeconds(Player player) {
        return getConfiguredInt(player, BonusType.TOTEM_EFFECTS, "strengthDurationSeconds", this.totemStrengthDurationSeconds);
    }

    public int getSantaSnowTickInterval() {
        return this.santaSnowTickInterval;
    }

    public int getSantaSnowTickInterval(Player player) {
        return getConfiguredInt(player, BonusType.SANTA_SNOW_TRAIL, "tickInterval", this.santaSnowTickInterval);
    }

    public int getSantaSnowDurationTicks() {
        return this.santaSnowDurationTicks;
    }

    public int getSantaSnowDurationTicks(Player player) {
        return getConfiguredInt(player, BonusType.SANTA_SNOW_TRAIL, "durationTicks", this.santaSnowDurationTicks);
    }

    public boolean isSantaSnowBlockedReplace(Material material) {
        return this.santaSnowBlockedReplaceMaterials.contains(material);
    }

    public boolean isSantaSnowBlockedReplace(Player player, Material material) {
        Optional<BonusDefinition> bonus = findConfiguredBonus(player, BonusType.SANTA_SNOW_TRAIL);
        if (bonus.isPresent() && bonus.get().has("blockedReplaceMaterials")) {
            Object raw = bonus.get().settings().get("blockedReplaceMaterials");
            if (raw instanceof Iterable<?> iterable) {
                for (Object entry : iterable) {
                    Material configured = Material.matchMaterial(String.valueOf(entry));
                    if (configured == material) {
                        return true;
                    }
                }
                return false;
            }
        }
        return isSantaSnowBlockedReplace(material);
    }

    public boolean isStoneForExtraExp(Material material) {
        return material == Material.STONE || material == Material.DEEPSLATE
                || material == Material.COBBLESTONE || material == Material.COBBLED_DEEPSLATE;
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            refreshPotionEffects(player);
            clearNegativeEffects(player);
        }
    }

    private void load(ConfigManager configManager) {
        YamlConfiguration configuration = configManager.load("config.yml").configuration();
        this.removableNegativeEffects.clear();
        this.doubleDropSettings.clear();
        this.santaSnowBlockedReplaceMaterials.clear();
        this.vampireKissHealPercent = configuration.getDouble("vampireKissHealPercent", 7.0D);
        this.moneyRobMaxAmount = configuration.getDouble("moneyRob.maxAmount", 1_600_000.0D);
        this.opponentMarkDurationSeconds = configuration.getInt("opponentMark.durationSeconds", 8);
        this.opponentMarkDamageBonusPercent = configuration.getDouble("opponentMark.damageBonusPercent", 8.0D);
        this.opponentMarkCooldownSeconds = configuration.getInt("opponentMark.cooldownSeconds", 20);
        this.infectionDurationSeconds = configuration.getInt("infection.durationSeconds", 8);
        this.infectionDamageBonusPercent = configuration.getDouble("infection.damageBonusPercent", 8.0D);
        this.infectionCooldownSeconds = configuration.getInt("infection.cooldownSeconds", 20);
        this.mirrorPainRequiredSneaks = configuration.getInt("mirrorPain.requiredSneaks", 3);
        this.mirrorPainActivationWindowSeconds = configuration.getInt("mirrorPain.activationWindowSeconds", 3);
        this.mirrorPainActiveDurationSeconds = configuration.getInt("mirrorPain.activeDurationSeconds", 10);
        this.mirrorPainCooldownSeconds = configuration.getInt("mirrorPain.cooldownSeconds", 20);
        this.doubleJumpCooldownSeconds = configuration.getInt("doubleJump.cooldownSeconds", 15);
        this.totemStrengthDurationSeconds = configuration.getInt("totemEffects.strengthDurationSeconds", 10);
        this.santaSnowTickInterval = Math.max(1, configuration.getInt("santaSnow.tickInterval", 5));
        this.santaSnowDurationTicks = Math.max(20, configuration.getInt("santaSnow.durationTicks", 60));

        ConfigurationSection negativeEffectsSection = configuration.getConfigurationSection("negativeEffects");
        if (negativeEffectsSection != null) {
            for (String key : negativeEffectsSection.getKeys(false)) {
                if (!negativeEffectsSection.getBoolean(key)) {
                    continue;
                }

                PotionEffectType effectType = PotionEffectType.getByName(key.toUpperCase(Locale.ROOT));
                if (effectType != null) {
                    this.removableNegativeEffects.add(effectType);
                }
            }
        }

        ConfigurationSection doubleDropSection = configuration.getConfigurationSection("doubleDrop");
        this.doubleDropSettings.put(DoubleDropCategory.RAW_RESOURCES, parseMaterials(doubleDropSection, "rawResourceBlocks"));
        this.doubleDropSettings.put(DoubleDropCategory.FARM_DROPS, parseMaterials(doubleDropSection, "farmBlocks"));
        this.doubleDropSettings.put(DoubleDropCategory.FISHING_LOOT, parseMaterials(doubleDropSection, "fishingItems"));

        ConfigurationSection santaSnowSection = configuration.getConfigurationSection("santaSnow");
        this.santaSnowBlockedReplaceMaterials.addAll(parseMaterials(santaSnowSection, "blockedReplaceMaterials"));
    }

    private Set<PotionEffectType> getManagedEffects(Player player) {
        Set<PotionEffectType> effectTypes = new LinkedHashSet<>();
        if (this.plugin.getEquipmentService().getTotalBonus(player, BonusType.HASTE) > 0.0D) {
            effectTypes.add(PotionEffectType.HASTE);
        }
        if (this.plugin.getEquipmentService().getTotalBonus(player, BonusType.SPEED_BOOST) > 0.0D) {
            effectTypes.add(PotionEffectType.SPEED);
        }
        for (ManagedEffect effect : parseManagedEffects(player)) {
            effectTypes.add(effect.type());
        }
        return effectTypes;
    }

    private void applyBonusPotionEffects(Player player) {
        int hasteLevel = (int) Math.floor(this.plugin.getEquipmentService().getTotalBonus(player, BonusType.HASTE));
        if (hasteLevel > 0) {
            applyPotion(player, PotionEffectType.HASTE, hasteLevel - 1);
        }

        int speedLevel = (int) Math.floor(this.plugin.getEquipmentService().getTotalBonus(player, BonusType.SPEED_BOOST));
        if (speedLevel > 0) {
            applyPotion(player, PotionEffectType.SPEED, speedLevel - 1);
        }
    }

    private void applyPotion(Player player, PotionEffectType type, int amplifier) {
        PotionEffect current = player.getPotionEffect(type);
        if (current == null || current.getAmplifier() != amplifier || current.getDuration() <= 30) {
            player.addPotionEffect(new PotionEffect(type, 40, amplifier, false, false, true));
        }
    }

    private Set<ManagedEffect> parseManagedEffects(Player player) {
        Set<ManagedEffect> effects = new LinkedHashSet<>();
        this.plugin.getEquipmentService().getActive(player).forEach(active -> {
            for (String rawEffect : active.definition().effects()) {
                String normalized = rawEffect == null ? "" : rawEffect.trim();
                if (normalized.isEmpty()) {
                    continue;
                }

                String[] split = normalized.split(":", 2);
                PotionEffectType type = PotionEffectType.getByName(split[0].trim().toUpperCase(Locale.ROOT));
                if (type == null) {
                    continue;
                }

                int amplifier = 0;
                if (split.length == 2) {
                    try {
                        amplifier = Math.max(0, Integer.parseInt(split[1].trim()) - 1);
                    } catch (NumberFormatException ignored) {
                        amplifier = 0;
                    }
                }
                effects.add(new ManagedEffect(type, amplifier));
            }
        });
        return effects;
    }

    private Set<Material> parseMaterials(ConfigurationSection section, String path) {
        Set<Material> materials = EnumSet.noneOf(Material.class);
        if (section == null) {
            return materials;
        }

        for (String raw : section.getStringList(path)) {
            Material material = Material.matchMaterial(raw);
            if (material != null) {
                materials.add(material);
            }
        }
        return materials;
    }

    private Optional<BonusDefinition> findConfiguredBonus(Player player, BonusType type) {
        return this.plugin.getEquipmentService().getBonuses(player).stream()
                .filter(bonus -> bonus.type() == type)
                .findFirst();
    }

    private int getConfiguredInt(Player player, BonusType type, String key, int fallback) {
        return findConfiguredBonus(player, type)
                .map(bonus -> bonus.getInt(key, fallback))
                .orElse(fallback);
    }

    private double getConfiguredDouble(Player player, BonusType type, String key, double fallback) {
        return findConfiguredBonus(player, type)
                .map(bonus -> bonus.getDouble(key, fallback))
                .orElse(fallback);
    }

    private record ManagedEffect(PotionEffectType type, int amplifier) {
    }
}

package xyz.kulka.service;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ArmorDurabilityPreviewService {

    private final KulkoSzafka plugin;
    private final Map<UUID, ArmorStand> holograms = new HashMap<>();

    public ArmorDurabilityPreviewService(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 10L, 10L);
    }

    public void stop() {
        this.holograms.values().forEach(ArmorStand::remove);
        this.holograms.clear();
    }

    private void tick() {
        boolean hasViewers = Bukkit.getOnlinePlayers().stream().anyMatch(this::canViewArmorDurability);
        if (!hasViewers) {
            stop();
            return;
        }

        for (Player target : Bukkit.getOnlinePlayers()) {
            String durabilityText = formatArmorDurability(target);
            if (durabilityText.isBlank()) {
                removeHologram(target.getUniqueId());
                continue;
            }

            ArmorStand hologram = ensureHologram(target);
            hologram.setCustomName("§a" + durabilityText);
            hologram.teleport(target.getLocation().add(0.0D, 2.0D, 0.0D));

            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (canViewArmorDurability(viewer)) {
                    viewer.showEntity(this.plugin, hologram);
                } else {
                    viewer.hideEntity(this.plugin, hologram);
                }
            }
        }

        for (UUID playerId : new HashSet<>(this.holograms.keySet())) {
            if (Bukkit.getPlayer(playerId) == null) {
                removeHologram(playerId);
            }
        }
    }

    private ArmorStand ensureHologram(Player target) {
        ArmorStand current = this.holograms.get(target.getUniqueId());
        if (current != null && !current.isDead()) {
            return current;
        }

        Location location = target.getLocation().add(0.0D, 2.0D, 0.0D);
        ArmorStand stand = (ArmorStand) target.getWorld().spawnEntity(location, EntityType.ARMOR_STAND);
        stand.setVisible(false);
        stand.setMarker(true);
        stand.setGravity(false);
        stand.setInvulnerable(true);
        stand.setSmall(true);
        stand.setPersistent(false);
        stand.setCustomNameVisible(true);
        this.holograms.put(target.getUniqueId(), stand);
        return stand;
    }

    private void removeHologram(UUID playerId) {
        ArmorStand hologram = this.holograms.remove(playerId);
        if (hologram != null) {
            hologram.remove();
        }
    }

    private boolean canViewArmorDurability(Player viewer) {
        return this.plugin.getEquipmentService().getTotalBonus(viewer, BonusType.OPPONENT_ARMOR_PREVIEW) > 0.0D;
    }

    private String formatArmorDurability(Player target) {
        ItemStack boots = target.getInventory().getBoots();
        ItemStack leggings = target.getInventory().getLeggings();
        ItemStack chestplate = target.getInventory().getChestplate();
        ItemStack helmet = target.getInventory().getHelmet();
        return Stream.of(
                        formatPiece(boots),
                        formatPiece(leggings),
                        formatPiece(chestplate),
                        formatPiece(helmet)
                )
                .filter(text -> !text.isBlank())
                .collect(Collectors.joining(" "));
    }

    private String formatPiece(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType() == Material.AIR || itemStack.getType().getMaxDurability() <= 0) {
            return "";
        }

        ItemMeta meta = itemStack.getItemMeta();
        int damage = meta instanceof Damageable damageable ? damageable.getDamage() : 0;
        int maxDurability = itemStack.getType().getMaxDurability();
        return String.valueOf(Math.max(0, maxDurability - damage));
    }
}

package xyz.kulka.service;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.Vector;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.equipment.ActiveCosmetic;
import xyz.kulka.equipment.CosmeticKind;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PetVisualService implements Listener {

    private final KulkoSzafka plugin;
    private final Map<UUID, ArmorStand> petEntities = new HashMap<>();
    private final Map<UUID, String> petVisualIds = new HashMap<>();

    public PetVisualService(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 2L, 2L);
    }

    public void stop() {
        this.petEntities.values().forEach(ArmorStand::remove);
        this.petEntities.clear();
        this.petVisualIds.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        removePet(event.getPlayer().getUniqueId());
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Optional<ActiveCosmetic> activePet = this.plugin.getEquipmentService().getActive(player, CosmeticKind.PET);
            if (activePet.isEmpty()) {
                removePet(player.getUniqueId());
                continue;
            }

            ArmorStand stand = ensurePet(player, activePet.get());
            updatePetPosition(player, stand);
        }
    }

    private ArmorStand ensurePet(Player owner, ActiveCosmetic activePet) {
        ArmorStand current = this.petEntities.get(owner.getUniqueId());
        String currentId = this.petVisualIds.get(owner.getUniqueId());
        if (current != null && current.isValid() && activePet.definition().id().equalsIgnoreCase(currentId)
                && current.getWorld().equals(owner.getWorld())) {
            updatePetAppearance(owner, current, activePet);
            return current;
        }

        removePet(owner.getUniqueId());
        Location spawnLocation = computePetLocation(owner);
        ArmorStand stand = (ArmorStand) owner.getWorld().spawnEntity(spawnLocation, EntityType.ARMOR_STAND);
        stand.setInvisible(true);
        stand.setMarker(true);
        stand.setSmall(true);
        stand.setGravity(false);
        stand.setSilent(true);
        stand.setInvulnerable(true);
        stand.setCollidable(false);
        stand.setCustomNameVisible(true);
        stand.setBasePlate(false);
        updatePetAppearance(owner, stand, activePet);
        this.petEntities.put(owner.getUniqueId(), stand);
        this.petVisualIds.put(owner.getUniqueId(), activePet.definition().id());
        return stand;
    }

    private void updatePetAppearance(Player owner, ArmorStand stand, ActiveCosmetic activePet) {
        stand.setCustomName(colorize(activePet.definition().prefix().replace("{player}", owner.getName())));
        stand.getEquipment().setHelmet(createHead(activePet.definition().skullTexture()));
    }

    private void updatePetPosition(Player owner, ArmorStand stand) {
        Location target = computePetLocation(owner);
        stand.teleport(target);
    }

    private Location computePetLocation(Player player) {
        Location location = player.getLocation().clone();
        Vector forward = location.getDirection().setY(0.0D);
        if (forward.lengthSquared() == 0.0D) {
            forward = new Vector(0, 0, 1);
        }
        forward.normalize();
        Vector right = new Vector(-forward.getZ(), 0.0D, forward.getX()).normalize();

        Vector offset = forward.multiply(-0.9D).add(right.multiply(0.65D));
        return location.add(offset).add(0.0D, 0.15D, 0.0D);
    }

    private ItemStack createHead(String texture) {
        ItemStack head = new ItemStack(org.bukkit.Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null && texture != null && !texture.isBlank()) {
            PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
            profile.setProperty(new ProfileProperty("textures", texture));
            meta.setPlayerProfile(profile);
            head.setItemMeta(meta);
        }
        return head;
    }

    private void removePet(UUID playerId) {
        ArmorStand stand = this.petEntities.remove(playerId);
        if (stand != null) {
            stand.remove();
        }
        this.petVisualIds.remove(playerId);
    }

    private String colorize(String text) {
        return text.replace('&', '§');
    }
}

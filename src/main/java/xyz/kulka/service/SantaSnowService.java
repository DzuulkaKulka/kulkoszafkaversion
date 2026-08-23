package xyz.kulka.service;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class SantaSnowService implements Listener {

    private final KulkoSzafka plugin;
    private final Map<Location, TemporarySnowBlock> temporarySnow = new HashMap<>();

    public SantaSnowService(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        clearAll();
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (this.temporarySnow.containsKey(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    private void tick() {
        long now = System.currentTimeMillis();

        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean hasSantaSnowTrail = hasSantaSnowTrail(player);
            if (hasSantaSnowTrail && shouldTickFor(player, now)) {
                placeSnowUnderPlayer(player, now);
            }

            if (!hasSantaSnowTrail && isStandingOnTemporarySnow(player)) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0, false, false, true));
            }
        }

        Iterator<Map.Entry<Location, TemporarySnowBlock>> iterator = this.temporarySnow.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Location, TemporarySnowBlock> entry = iterator.next();
            if (entry.getValue().expiresAt() > now) {
                continue;
            }

            restoreOriginalBlock(entry.getKey(), entry.getValue());
            iterator.remove();
        }
    }

    private void placeSnowUnderPlayer(Player player, long now) {
        Block block = player.getLocation().getBlock();
        Block below = block.getRelative(0, -1, 0);
        if (!below.getType().isSolid() || this.plugin.getCosmeticPowerService().isSantaSnowBlockedReplace(player, below.getType())) {
            return;
        }

        TemporarySnowBlock existing = this.temporarySnow.get(block.getLocation());
        if (existing != null) {
            this.temporarySnow.put(block.getLocation(), existing.withExpiresAt(now + getSnowLifetimeMillis(player)));
            return;
        }

        Material currentType = block.getType();
        if (currentType == Material.SNOW) {
            this.temporarySnow.put(block.getLocation(), new TemporarySnowBlock(now + getSnowLifetimeMillis(player), Material.AIR.createBlockData()));
            return;
        }

        if (this.plugin.getCosmeticPowerService().isSantaSnowBlockedReplace(player, currentType)) {
            return;
        }

        if (currentType != Material.AIR && currentType.isSolid() && !block.isPassable()) {
            return;
        }

        BlockData originalData = block.getBlockData().clone();
        block.setType(Material.SNOW, false);
        this.temporarySnow.put(block.getLocation(), new TemporarySnowBlock(now + getSnowLifetimeMillis(player), originalData));
    }

    private void restoreOriginalBlock(Location location, TemporarySnowBlock temporarySnowBlock) {
        Block block = location.getBlock();
        if (block.getType() == Material.SNOW || block.getType() == Material.AIR) {
            block.setBlockData(temporarySnowBlock.originalBlockData(), false);
        }
    }

    private long getSnowLifetimeMillis(Player player) {
        return this.plugin.getCosmeticPowerService().getSantaSnowDurationTicks(player) * 50L;
    }

    private boolean hasSantaSnowTrail(Player player) {
        return this.plugin.getEquipmentService().getTotalBonus(player, BonusType.SANTA_SNOW_TRAIL) > 0.0D;
    }

    private boolean shouldTickFor(Player player, long now) {
        int interval = Math.max(1, this.plugin.getCosmeticPowerService().getSantaSnowTickInterval(player));
        return (now / 50L) % interval == 0L;
    }

    private boolean isStandingOnTemporarySnow(Player player) {
        Block feet = player.getLocation().getBlock();
        Block below = feet.getRelative(0, -1, 0);
        return this.temporarySnow.containsKey(feet.getLocation()) || this.temporarySnow.containsKey(below.getLocation());
    }

    private void clearAll() {
        for (Map.Entry<Location, TemporarySnowBlock> entry : this.temporarySnow.entrySet()) {
            restoreOriginalBlock(entry.getKey(), entry.getValue());
        }
        this.temporarySnow.clear();
    }

    private record TemporarySnowBlock(long expiresAt, BlockData originalBlockData) {

        private TemporarySnowBlock withExpiresAt(long newExpiresAt) {
            return new TemporarySnowBlock(newExpiresAt, this.originalBlockData);
        }
    }
}

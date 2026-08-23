package xyz.kulka.listener;

import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.projectiles.ProjectileSource;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusType;

public final class CosmeticEffectListener implements Listener {

    private final KulkoSzafka plugin;
    private final CosmeticGameplayListener gameplayListener;

    public CosmeticEffectListener(KulkoSzafka plugin) {
        this.plugin = plugin;
        this.gameplayListener = new CosmeticGameplayListener(plugin);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        this.plugin.getEquipmentService().refresh(event.getPlayer());
        this.plugin.getCosmeticPowerService().refreshPotionEffects(event.getPlayer());
        this.plugin.getCosmeticPowerService().clearNegativeEffects(event.getPlayer());
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player reflectedTarget
                && this.plugin.getCostumeAbilityService().consumeReflectedTarget(reflectedTarget)) {
            return;
        }

        Player attacker = resolveDamager(event.getDamager());
        if (attacker != null) {
            if (event.getEntity() instanceof Player target) {
                this.plugin.getCostumeAbilityService().handleCombat(event, attacker, target);
                if (event.isCancelled()) {
                    return;
                }
            }

            double increase = this.plugin.getEquipmentService().getTotalBonus(attacker, BonusType.DAMAGE_INCREASE);
            if (increase > 0.0D) {
                event.setDamage(event.getDamage() * (1.0D + (increase / 100.0D)));
            }

            double flatIncrease = this.plugin.getEquipmentService().getTotalBonus(attacker, BonusType.PLUS_DAMAGE);
            if (flatIncrease > 0.0D) {
                event.setDamage(event.getDamage() + flatIncrease);
            }

            double waterIncrease = this.plugin.getEquipmentService().getTotalBonus(attacker, BonusType.WATER_DAMAGE_INCREASE);
            if (waterIncrease > 0.0D && this.gameplayListener.isDamagingFromWater(attacker)) {
                event.setDamage(event.getDamage() * (1.0D + (waterIncrease / 100.0D)));
            }
        }

        if (event.getEntity() instanceof Player player) {
            double protection = this.plugin.getEquipmentService().getTotalBonus(player, BonusType.DAMAGE_PROTECTION);
            if (protection > 0.0D) {
                event.setDamage(event.getDamage() * (1.0D - (protection / 100.0D)));
            }

            double swordReduction = this.plugin.getEquipmentService().getTotalBonus(player, BonusType.SWORD_DAMAGE_REDUCTION);
            if (swordReduction > 0.0D && this.gameplayListener.isSwordAttack(event.getDamager())) {
                event.setDamage(event.getDamage() * (1.0D - (swordReduction / 100.0D)));
            }
        }

        if (attacker != null) {
            if (event.getEntity() instanceof Player target) {
                this.gameplayListener.sendCombatPreview(attacker, target);
            }
            this.gameplayListener.healFromVampireKiss(attacker, event.getDamage());
        }
    }

    @EventHandler
    public void onDamageTaken(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || event instanceof EntityDamageByEntityEvent) {
            return;
        }

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            double reduction = this.plugin.getEquipmentService().getTotalBonus(player, BonusType.FALL_DAMAGE_REDUCTION);
            if (reduction >= 100.0D) {
                event.setCancelled(true);
                return;
            }
            if (reduction > 0.0D) {
                event.setDamage(event.getDamage() * (1.0D - (reduction / 100.0D)));
            }
        }

        if (isDripstoneDamage(event)) {
            if (this.plugin.getCostumeAbilityService().isMirrorPainCurrentlyActive(player)) {
                event.setCancelled(true);
                return;
            }

            double dripstoneReduction = this.plugin.getEquipmentService().getTotalBonus(player, BonusType.DRIPSTONE_DAMAGE_REDUCTION);
            if (dripstoneReduction >= 100.0D) {
                event.setCancelled(true);
                return;
            }
            if (dripstoneReduction > 0.0D) {
                event.setDamage(event.getDamage() * (1.0D - (dripstoneReduction / 100.0D)));
            }
        }

        double protection = this.plugin.getEquipmentService().getTotalBonus(player, BonusType.DAMAGE_PROTECTION);
        if (protection > 0.0D) {
            event.setDamage(event.getDamage() * (1.0D - (protection / 100.0D)));
        }
    }

    private Player resolveDamager(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        if (entity instanceof org.bukkit.entity.Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player;
            }
        }
        if (entity instanceof AreaEffectCloud cloud) {
            ProjectileSource source = cloud.getSource();
            if (source instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    private boolean isDripstoneDamage(EntityDamageEvent event) {
        String cause = event.getCause().name();
        return cause.contains("STALACTITE") || cause.contains("STALAGMITE") || cause.contains("DRIPSTONE");
    }
}

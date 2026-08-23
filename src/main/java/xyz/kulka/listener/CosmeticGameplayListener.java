package xyz.kulka.listener;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusType;
import xyz.kulka.service.CosmeticPowerService;

import java.util.Collection;
import java.util.Locale;

public final class CosmeticGameplayListener implements Listener {

    private static final Attribute MAX_HEALTH_ATTRIBUTE = resolveMaxHealthAttribute();

    private final KulkoSzafka plugin;

    public CosmeticGameplayListener(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onFoodChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        if (event.getFoodLevel() < player.getFoodLevel()
                && this.plugin.getEquipmentService().getTotalBonus(player, BonusType.NEVER_HUNGRY) > 0.0D) {
            event.setCancelled(true);
            player.setFoodLevel(20);
            player.setSaturation(Math.max(player.getSaturation(), 20.0F));
        }
    }

    @EventHandler
    public void onBlockDrop(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        if (this.plugin.getEquipmentService().getTotalBonus(player, BonusType.DOUBLE_DROP) <= 0.0D) {
            return;
        }

        Material type = event.getBlockState().getType();
        boolean rawResourceDrop = this.plugin.getCosmeticPowerService().isDoubleDropMaterialConfigured(
                CosmeticPowerService.DoubleDropCategory.RAW_RESOURCES,
                type
        );
        boolean farmDrop = this.plugin.getCosmeticPowerService().isDoubleDropMaterialConfigured(
                CosmeticPowerService.DoubleDropCategory.FARM_DROPS,
                type
        );

        if (!rawResourceDrop && !farmDrop) {
            return;
        }

        duplicateDrops(event.getItems(), event.getBlock().getLocation());
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item item)) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack stack = item.getItemStack();
        if (this.plugin.getEquipmentService().getTotalBonus(player, BonusType.FISHING_LUCK) > 0.0D) {
            stack.setAmount(stack.getAmount() * 2);
        }

        if (this.plugin.getEquipmentService().getTotalBonus(player, BonusType.DOUBLE_DROP) > 0.0D
                && this.plugin.getCosmeticPowerService().isDoubleDropMaterialConfigured(
                        CosmeticPowerService.DoubleDropCategory.FISHING_LOOT,
                        stack.getType()
                )) {
            stack.setAmount(stack.getAmount() * 2);
        }
    }

    @EventHandler
    public void onEndermanDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Enderman) || event.getEntity().getKiller() == null) {
            return;
        }

        Player killer = event.getEntity().getKiller();
        double multiplier = this.plugin.getEquipmentService().getTotalBonus(killer, BonusType.MORE_ENDERPEARL);
        if (multiplier <= 0.0D) {
            return;
        }

        for (ItemStack drop : event.getDrops()) {
            if (drop.getType() == Material.ENDER_PEARL) {
                drop.setAmount((int) Math.max(drop.getAmount(), Math.round(drop.getAmount() * multiplier)));
            }
        }
    }

    @EventHandler
    public void onStoneBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        double moreExp = this.plugin.getEquipmentService().getTotalBonus(player, BonusType.MORE_EXP);
        if (moreExp > 0.0D && this.plugin.getCosmeticPowerService().isStoneForExtraExp(event.getBlock().getType())) {
            event.setExpToDrop(event.getExpToDrop() + (int) Math.ceil(moreExp));
        }
    }

    @EventHandler
    public void onArmorDamage(PlayerItemDamageEvent event) {
        Player player = event.getPlayer();
        double armorSave = this.plugin.getEquipmentService().getTotalBonus(player, BonusType.ARMOR_SAVE);
        if (armorSave <= 0.0D) {
            return;
        }

        double reductionPercent = Math.min(100.0D, armorSave * 5.0D);
        int reducedDamage = (int) Math.floor(event.getDamage() * (1.0D - (reductionPercent / 100.0D)));
        event.setDamage(Math.max(0, reducedDamage));
    }

    public void sendCombatPreview(Player attacker, Player target) {
        boolean showHealth = this.plugin.getEquipmentService().getTotalBonus(attacker, BonusType.OPPONENT_HEALTH_PREVIEW) > 0.0D;
        boolean showArmor = this.plugin.getEquipmentService().getTotalBonus(attacker, BonusType.OPPONENT_ARMOR_PREVIEW) > 0.0D;
        if (!showHealth && !showArmor) {
            return;
        }

        StringBuilder builder = new StringBuilder("§c").append(target.getName());
        if (showHealth) {
            builder.append(" §8| §c❤ §f").append(String.format(Locale.US, "%.1f", target.getHealth()));
        }
        if (showHealth) {
            attacker.sendActionBar(Component.text(builder.toString()));
        }
    }

    public boolean isSwordAttack(Entity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        return player.getInventory().getItemInMainHand().getType().name().endsWith("_SWORD");
    }

    public boolean isDamagingFromWater(Player player) {
        return player.isInWater() || player.isUnderWater();
    }

    public void healFromVampireKiss(Player attacker, double dealtDamage) {
        if (this.plugin.getEquipmentService().getTotalBonus(attacker, BonusType.VAMPIRE_KISS) <= 0.0D) {
            return;
        }

        double healAmount = dealtDamage * (this.plugin.getCosmeticPowerService().getVampireKissHealPercent(attacker) / 100.0D);
        double maxHealth = attacker.getAttribute(MAX_HEALTH_ATTRIBUTE) == null ? 20.0D : attacker.getAttribute(MAX_HEALTH_ATTRIBUTE).getValue();
        attacker.setHealth(Math.min(maxHealth, attacker.getHealth() + healAmount));
    }

    private void duplicateDrops(Collection<Item> drops, Location location) {
        if (location.getWorld() == null) {
            return;
        }
        for (Item item : drops) {
            location.getWorld().dropItemNaturally(location, item.getItemStack().clone());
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

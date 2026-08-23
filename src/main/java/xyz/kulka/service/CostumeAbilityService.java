package xyz.kulka.service;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.BonusType;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class CostumeAbilityService implements Listener {

    private static final DecimalFormat MONEY_FORMAT = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));

    private final KulkoSzafka plugin;
    private final Map<UUID, AppliedStatus> activeMarks = new HashMap<>();
    private final Map<UUID, AppliedStatus> activeInfections = new HashMap<>();
    private final Map<UUID, Long> markCooldownUntil = new HashMap<>();
    private final Map<UUID, Long> infectionCooldownUntil = new HashMap<>();
    private final Map<UUID, SneakSequence> mirrorSequences = new HashMap<>();
    private final Map<UUID, MirrorPainState> mirrorStates = new HashMap<>();
    private final Map<UUID, Long> mirrorCooldownUntil = new HashMap<>();
    private final Map<UUID, BossBar> mirrorBossBars = new HashMap<>();
    private final Map<UUID, TargetAbilityActiveDisplay> targetAbilityActiveDisplays = new HashMap<>();
    private final Map<UUID, TargetAbilityCooldownDisplay> targetAbilityCooldownDisplays = new HashMap<>();
    private final Map<UUID, BossBar> targetAbilityBossBars = new HashMap<>();
    private final Map<UUID, Long> doubleJumpCooldowns = new HashMap<>();
    private final Set<UUID> reflectedTargets = new HashSet<>();

    public CostumeAbilityService(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 2L, 2L);
    }

    public void stop() {
        for (BossBar bossBar : this.mirrorBossBars.values()) {
            bossBar.removeAll();
            bossBar.setVisible(false);
        }
        this.mirrorBossBars.clear();
        for (BossBar bossBar : this.targetAbilityBossBars.values()) {
            bossBar.removeAll();
            bossBar.setVisible(false);
        }
        this.targetAbilityBossBars.clear();
        this.targetAbilityActiveDisplays.clear();
        this.targetAbilityCooldownDisplays.clear();
    }

    public boolean consumeReflectedTarget(Player player) {
        return this.reflectedTargets.remove(player.getUniqueId());
    }

    public boolean isMirrorPainCurrentlyActive(Player player) {
        return isMirrorPainActive(player, System.currentTimeMillis());
    }

    public void handleCombat(EntityDamageByEntityEvent event, Player attacker, Player target) {
        long now = System.currentTimeMillis();
        cleanupStatuses(now);

        AppliedStatus mark = this.activeMarks.get(target.getUniqueId());
        if (isOwnedBy(mark, attacker, now)) {
            event.setDamage(event.getDamage() * (1.0D + (mark.damageBonusPercent() / 100.0D)));
        }

        AppliedStatus infection = this.activeInfections.get(target.getUniqueId());
        if (isOwnedBy(infection, attacker, now)) {
            event.setDamage(event.getDamage() * (1.0D + (infection.damageBonusPercent() / 100.0D)));
        }

        MirrorPainState mirrorState = this.mirrorStates.get(target.getUniqueId());
        if (mirrorState != null && mirrorState.activeUntil() > now) {
            double reflectedDamage = mirrorState.reflectDamage();
            double knockbackMultiplier = mirrorState.knockbackMultiplier();
            event.setCancelled(true);
            this.reflectedTargets.add(attacker.getUniqueId());
            attacker.damage(reflectedDamage, target);
            if (knockbackMultiplier != 1.0D) {
                Bukkit.getScheduler().runTask(this.plugin, () -> attacker.setVelocity(attacker.getVelocity().multiply(knockbackMultiplier)));
            }
            this.plugin.getMessageService().send(attacker, "mirrorPainReflectedAttacker", Map.of(
                    "reflector", target.getName()
            ));
            this.plugin.getMessageService().send(target, "mirrorPainReflectedVictim", Map.of(
                    "attacker", attacker.getName()
            ));
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        handleTargetInteract(event.getPlayer(), event.getRightClicked(), event.getHand());
    }

    @EventHandler
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        handleTargetInteract(event.getPlayer(), event.getRightClicked(), event.getHand());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (killer == null) {
            return;
        }

        if (!hasBonus(killer, BonusType.MONEY_ROB)) {
            return;
        }

        double percent = this.plugin.getEquipmentService().getTotalBonus(killer, BonusType.MONEY_ROB);
        double maxAmount = this.plugin.getCosmeticPowerService().getMoneyRobMaxAmount(killer);
        double amount = 0.0D;

        if (this.plugin.getEconomyService().isAvailable()) {
            try {
                double balance = this.plugin.getEconomyService().getBalance(victim);
                amount = this.plugin.getEconomyService().transfer(victim, killer, Math.min(maxAmount, balance * (percent / 100.0D)));
            } catch (ReflectiveOperationException ignored) {
                amount = 0.0D;
            }
        }

        if (amount <= 0.0D) {
            return;
        }

        String formattedAmount = MONEY_FORMAT.format(amount);
        this.plugin.getMessageService().send(killer, "economyMoneyRobbed", Map.of(
                "amount", formattedAmount,
                "VICTIM", victim.getName()
        ));
        this.plugin.getMessageService().send(victim, "economyMoneyStolen", Map.of(
                "amount", formattedAmount,
                "ATTACKER", killer.getName()
        ));
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!event.isSneaking() || !hasBonus(player, BonusType.MIRROR_PAIN)) {
            return;
        }

        long now = System.currentTimeMillis();
        if (isMirrorPainActive(player, now)) {
            return;
        }

        long cooldownUntil = this.mirrorCooldownUntil.getOrDefault(player.getUniqueId(), 0L);
        if (cooldownUntil > now) {
            BossBar bossBar = ensureMirrorBossBar(player);
            double secondsLeft = Math.ceil((cooldownUntil - now) / 1000.0D);
            double progress = (cooldownUntil - now) / (this.plugin.getCosmeticPowerService().getMirrorPainCooldownSeconds(player) * 1000.0D);
            this.plugin.getMessageService().updateBossBar(bossBar, "mirrorPainCooldown", Map.of(
                    "time", String.valueOf((int) secondsLeft)
            ), progress);
            return;
        }

        SneakSequence sequence = this.mirrorSequences.get(player.getUniqueId());
        long activationWindowMillis = this.plugin.getCosmeticPowerService().getMirrorPainActivationWindowSeconds(player) * 1000L;
        int requiredSneaks = this.plugin.getCosmeticPowerService().getMirrorPainRequiredSneaks(player);
        int count = 1;
        long expiresAt = now + activationWindowMillis;

        if (sequence != null && sequence.expiresAt() >= now) {
            count = sequence.count() + 1;
            expiresAt = sequence.expiresAt();
        }

        if (count >= requiredSneaks) {
            this.mirrorSequences.remove(player.getUniqueId());
            int activeDurationSeconds = this.plugin.getCosmeticPowerService().getMirrorPainActiveDurationSeconds(player);
            long activeUntil = now + (activeDurationSeconds * 1000L);
            this.mirrorStates.put(player.getUniqueId(), new MirrorPainState(
                    activeUntil,
                    activeDurationSeconds,
                    this.plugin.getCosmeticPowerService().getMirrorPainReflectDamage(player),
                    this.plugin.getCosmeticPowerService().getMirrorPainReflectKnockbackMultiplier(player)
            ));
            this.mirrorCooldownUntil.put(player.getUniqueId(),
                    activeUntil + (this.plugin.getCosmeticPowerService().getMirrorPainCooldownSeconds(player) * 1000L));
            this.plugin.getMessageService().send(player, "mirrorPainActivated", Map.of());
            BossBar bossBar = ensureMirrorBossBar(player);
            this.plugin.getMessageService().updateBossBar(bossBar, "mirrorPainActive", Map.of(
                    "seconds", String.valueOf(activeDurationSeconds)
            ), 1.0D);
            return;
        }

        this.mirrorSequences.put(player.getUniqueId(), new SneakSequence(count, expiresAt));
        BossBar bossBar = ensureMirrorBossBar(player);
        double progress = Math.max(0.0D, Math.min(1.0D, activationWindowMillis <= 0L ? 0.0D : (expiresAt - now) / (double) activationWindowMillis));
        this.plugin.getMessageService().updateBossBar(bossBar, "mirrorPainBar", Map.of(
                "remaining", String.valueOf(requiredSneaks - count),
                "seconds", String.valueOf((int) Math.ceil((expiresAt - now) / 1000.0D))
        ), progress);
    }

    @EventHandler
    public void onFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!hasBonus(player, BonusType.DOUBLE_JUMP) || !supportsDoubleJump(player)) {
            return;
        }

        long now = System.currentTimeMillis();
        if (this.doubleJumpCooldowns.getOrDefault(player.getUniqueId(), 0L) > now) {
            event.setCancelled(true);
            player.setAllowFlight(false);
            return;
        }

        event.setCancelled(true);
        player.setFlying(false);
        player.setAllowFlight(false);
        player.setVelocity(player.getLocation().getDirection().multiply(0.6D).setY(0.85D));
        this.doubleJumpCooldowns.put(player.getUniqueId(),
                now + (this.plugin.getCosmeticPowerService().getDoubleJumpCooldownSeconds(player) * 1000L));
    }

    @EventHandler
    public void onTotem(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player) || !hasBonus(player, BonusType.TOTEM_EFFECTS)) {
            return;
        }

        int durationTicks = this.plugin.getCosmeticPowerService().getTotemStrengthDurationSeconds(player) * 20;
        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, durationTicks, 1, false, true, true));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        removeMirrorBossBar(playerId);
        this.mirrorSequences.remove(playerId);
        this.mirrorStates.remove(playerId);
        this.mirrorCooldownUntil.remove(playerId);
        this.markCooldownUntil.remove(playerId);
        this.infectionCooldownUntil.remove(playerId);
        this.doubleJumpCooldowns.remove(playerId);
        this.activeMarks.remove(playerId);
        this.activeInfections.remove(playerId);
        this.reflectedTargets.remove(playerId);
        removeTargetAbilityBossBar(playerId);
        this.targetAbilityCooldownDisplays.remove(playerId);
        this.targetAbilityActiveDisplays.remove(playerId);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        cleanupStatuses(now);

        for (Player player : Bukkit.getOnlinePlayers()) {
            tickMirrorPain(player, now);
            tickTargetAbilityDisplay(player, now);
            tickDolphinGrace(player);
            tickDoubleJump(player, now);
        }
    }

    private void tickMirrorPain(Player player, long now) {
        MirrorPainState state = this.mirrorStates.get(player.getUniqueId());
        if (state == null || state.activeUntil() <= now) {
            this.mirrorStates.remove(player.getUniqueId());
        } else {
            BossBar bossBar = ensureMirrorBossBar(player);
            double secondsLeft = Math.ceil((state.activeUntil() - now) / 1000.0D);
            double progress = (state.activeUntil() - now) / (state.totalDurationSeconds() * 1000.0D);
            this.plugin.getMessageService().updateBossBar(bossBar, "mirrorPainActive", Map.of(
                    "seconds", String.valueOf((int) secondsLeft)
            ), progress);
            return;
        }

        SneakSequence sequence = this.mirrorSequences.get(player.getUniqueId());
        if (sequence != null && sequence.expiresAt() > now) {
            BossBar bossBar = ensureMirrorBossBar(player);
            double totalMillis = this.plugin.getCosmeticPowerService().getMirrorPainActivationWindowSeconds(player) * 1000.0D;
            double remainingMillis = Math.max(0.0D, sequence.expiresAt() - now);
            double progress = totalMillis <= 0.0D ? 0.0D : remainingMillis / totalMillis;
            this.plugin.getMessageService().updateBossBar(bossBar, "mirrorPainBar", Map.of(
                    "remaining", String.valueOf(this.plugin.getCosmeticPowerService().getMirrorPainRequiredSneaks(player) - sequence.count()),
                    "seconds", String.valueOf((int) Math.ceil(remainingMillis / 1000.0D))
            ), progress);
            return;
        }

        long cooldownUntil = this.mirrorCooldownUntil.getOrDefault(player.getUniqueId(), 0L);
        if (cooldownUntil > now) {
            BossBar bossBar = ensureMirrorBossBar(player);
            double secondsLeft = Math.ceil((cooldownUntil - now) / 1000.0D);
            double progress = (cooldownUntil - now) / (this.plugin.getCosmeticPowerService().getMirrorPainCooldownSeconds(player) * 1000.0D);
            this.plugin.getMessageService().updateBossBar(bossBar, "mirrorPainCooldown", Map.of(
                    "time", String.valueOf((int) secondsLeft)
            ), progress);
            return;
        }

        removeMirrorBossBar(player.getUniqueId());
    }

    private void tickDolphinGrace(Player player) {
        if (!hasBonus(player, BonusType.DOLPHIN_GRACE) || !player.isInWater() && !player.isUnderWater()) {
            return;
        }

        player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 60, 0, false, false, true));
    }

    private void tickDoubleJump(Player player, long now) {
        if (!hasBonus(player, BonusType.DOUBLE_JUMP) || !supportsDoubleJump(player)) {
            if (supportsDoubleJump(player)) {
                player.setAllowFlight(false);
            }
            return;
        }

        if (player.isOnGround() && this.doubleJumpCooldowns.getOrDefault(player.getUniqueId(), 0L) <= now) {
            player.setAllowFlight(true);
        }
    }

    private BossBar ensureMirrorBossBar(Player player) {
        BossBar bossBar = this.mirrorBossBars.get(player.getUniqueId());
        if (bossBar != null) {
            if (!bossBar.getPlayers().contains(player)) {
                bossBar.addPlayer(player);
            }
            return bossBar;
        }

        BossBar created = this.plugin.getMessageService().createBossBar("mirrorPainActive", Map.of(
                "seconds", String.valueOf(this.plugin.getCosmeticPowerService().getMirrorPainActiveDurationSeconds(player))
        ), 1.0D);
        created.addPlayer(player);
        this.mirrorBossBars.put(player.getUniqueId(), created);
        return created;
    }

    private void removeMirrorBossBar(UUID playerId) {
        BossBar bossBar = this.mirrorBossBars.remove(playerId);
        if (bossBar == null) {
            return;
        }
        bossBar.removeAll();
        bossBar.setVisible(false);
    }

    private void tickTargetAbilityDisplay(Player player, long now) {
        TargetAbilityActiveDisplay activeDisplay = this.targetAbilityActiveDisplays.get(player.getUniqueId());
        if (activeDisplay != null) {
            if (activeDisplay.expiresAt() > now) {
                BossBar bossBar = ensureTargetAbilityBossBar(player, activeDisplay.type(), getActiveMessageKey(activeDisplay.type()), Map.of(
                        "time", String.valueOf((int) Math.ceil((activeDisplay.expiresAt() - now) / 1000.0D)),
                        "target", activeDisplay.targetName()
                ));
                double totalMillis = Math.max(1000.0D, activeDisplay.totalDurationSeconds() * 1000.0D);
                double remainingMillis = Math.max(0.0D, activeDisplay.expiresAt() - now);
                this.plugin.getMessageService().updateBossBar(bossBar, getActiveMessageKey(activeDisplay.type()), Map.of(
                        "time", String.valueOf((int) Math.ceil(remainingMillis / 1000.0D)),
                        "target", activeDisplay.targetName()
                ), remainingMillis / totalMillis);
                return;
            }

            this.targetAbilityActiveDisplays.remove(player.getUniqueId());
            if (activeDisplay.cooldownUntil() > now) {
                this.targetAbilityCooldownDisplays.put(player.getUniqueId(), new TargetAbilityCooldownDisplay(
                        activeDisplay.type(),
                        activeDisplay.cooldownUntil(),
                        activeDisplay.totalCooldownSeconds()
                ));
            }
        }

        TargetAbilityCooldownDisplay display = this.targetAbilityCooldownDisplays.get(player.getUniqueId());
        if (display == null) {
            removeTargetAbilityBossBar(player.getUniqueId());
            return;
        }

        if (display.expiresAt() <= now) {
            this.targetAbilityCooldownDisplays.remove(player.getUniqueId());
            removeTargetAbilityBossBar(player.getUniqueId());
            return;
        }

        BossBar bossBar = ensureTargetAbilityBossBar(player, display.type(), getCooldownMessageKey(display.type()), Map.of(
                "time", "1"
        ));
        double totalMillis = Math.max(1000.0D, display.totalCooldownSeconds() * 1000.0D);
        double remainingMillis = Math.max(0.0D, display.expiresAt() - now);
        this.plugin.getMessageService().updateBossBar(bossBar, getCooldownMessageKey(display.type()), Map.of(
                "time", String.valueOf((int) Math.ceil(remainingMillis / 1000.0D))
        ), remainingMillis / totalMillis);
    }

    private BossBar ensureTargetAbilityBossBar(Player player, BonusType type, String messageKey, Map<String, String> placeholders) {
        BossBar bossBar = this.targetAbilityBossBars.get(player.getUniqueId());
        if (bossBar != null) {
            if (!bossBar.getPlayers().contains(player)) {
                bossBar.addPlayer(player);
            }
            return bossBar;
        }

        BossBar created = this.plugin.getMessageService().createBossBar(messageKey, placeholders, 1.0D);
        created.addPlayer(player);
        this.targetAbilityBossBars.put(player.getUniqueId(), created);
        return created;
    }

    private void removeTargetAbilityBossBar(UUID playerId) {
        BossBar bossBar = this.targetAbilityBossBars.remove(playerId);
        if (bossBar == null) {
            return;
        }
        bossBar.removeAll();
        bossBar.setVisible(false);
    }

    private void handleTargetInteract(Player attacker, org.bukkit.entity.Entity clickedEntity, EquipmentSlot hand) {
        if (hand != EquipmentSlot.HAND || !(clickedEntity instanceof Player target) || attacker.equals(target)) {
            return;
        }

        if (tryApplyTargetPower(attacker, target, BonusType.OPPONENT_MARK)) {
            return;
        }
        tryApplyTargetPower(attacker, target, BonusType.INFECTION);
    }

    private boolean tryApplyTargetPower(Player attacker, Player target, BonusType type) {
        if (!hasBonus(attacker, type)) {
            return false;
        }

        long now = System.currentTimeMillis();
        Map<UUID, Long> cooldownMap = getCooldownMap(type);
        long cooldownUntil = cooldownMap.getOrDefault(attacker.getUniqueId(), 0L);
        if (cooldownUntil > now) {
            TargetAbilityActiveDisplay activeDisplay = this.targetAbilityActiveDisplays.get(attacker.getUniqueId());
            if (activeDisplay != null && activeDisplay.expiresAt() > now) {
                tickTargetAbilityDisplay(attacker, now);
                return true;
            }
            this.targetAbilityCooldownDisplays.put(attacker.getUniqueId(), new TargetAbilityCooldownDisplay(
                    type,
                    cooldownUntil,
                    getCooldownSeconds(attacker, type)
            ));
            tickTargetAbilityDisplay(attacker, now);
            return true;
        }

        int durationSeconds = getDurationSeconds(attacker, type);
        double damageBonusPercent = getDamageBonusPercent(attacker, type);
        int cooldownSeconds = getCooldownSeconds(attacker, type);
        long expiresAt = now + (durationSeconds * 1000L);

        target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, durationSeconds * 20, 0, false, false, true));
        if (type == BonusType.OPPONENT_MARK) {
            this.activeMarks.put(target.getUniqueId(), new AppliedStatus(attacker.getUniqueId(), expiresAt, damageBonusPercent));
            this.plugin.getMessageService().send(attacker, "markApplied", Map.of("target", target.getName()));
            this.plugin.getMessageService().send(target, "markReceived", Map.of("marker", attacker.getName()));
        } else {
            this.activeInfections.put(target.getUniqueId(), new AppliedStatus(attacker.getUniqueId(), expiresAt, damageBonusPercent));
            this.plugin.getMessageService().send(attacker, "infectApplied", Map.of("target", target.getName()));
            this.plugin.getMessageService().send(target, "infectReceived", Map.of("attacker", attacker.getName()));
        }

        long cooldownExpiresAt = expiresAt + (cooldownSeconds * 1000L);
        cooldownMap.put(attacker.getUniqueId(), cooldownExpiresAt);
        this.targetAbilityCooldownDisplays.remove(attacker.getUniqueId());
        this.targetAbilityActiveDisplays.put(attacker.getUniqueId(), new TargetAbilityActiveDisplay(
                type,
                target.getName(),
                expiresAt,
                durationSeconds,
                cooldownExpiresAt,
                cooldownSeconds
        ));
        tickTargetAbilityDisplay(attacker, now);
        return true;
    }

    private Map<UUID, Long> getCooldownMap(BonusType type) {
        return type == BonusType.OPPONENT_MARK ? this.markCooldownUntil : this.infectionCooldownUntil;
    }

    private String getCooldownMessageKey(BonusType type) {
        return type == BonusType.OPPONENT_MARK ? "markCooldown" : "infectionCooldown";
    }

    private String getActiveMessageKey(BonusType type) {
        return type == BonusType.OPPONENT_MARK ? "markActive" : "infectionActive";
    }

    private int getDurationSeconds(Player player, BonusType type) {
        return type == BonusType.OPPONENT_MARK
                ? this.plugin.getCosmeticPowerService().getOpponentMarkDurationSeconds(player)
                : this.plugin.getCosmeticPowerService().getInfectionDurationSeconds(player);
    }

    private double getDamageBonusPercent(Player player, BonusType type) {
        return type == BonusType.OPPONENT_MARK
                ? this.plugin.getCosmeticPowerService().getOpponentMarkDamageBonusPercent(player)
                : this.plugin.getCosmeticPowerService().getInfectionDamageBonusPercent(player);
    }

    private int getCooldownSeconds(Player player, BonusType type) {
        return type == BonusType.OPPONENT_MARK
                ? this.plugin.getCosmeticPowerService().getOpponentMarkCooldownSeconds(player)
                : this.plugin.getCosmeticPowerService().getInfectionCooldownSeconds(player);
    }

    private boolean isMirrorPainActive(Player player, long now) {
        MirrorPainState state = this.mirrorStates.get(player.getUniqueId());
        return state != null && state.activeUntil() > now;
    }

    private boolean isOwnedBy(AppliedStatus status, Player attacker, long now) {
        return status != null && status.ownerId().equals(attacker.getUniqueId()) && status.expiresAt() > now;
    }

    private boolean hasBonus(Player player, BonusType type) {
        return this.plugin.getEquipmentService().getTotalBonus(player, type) > 0.0D;
    }

    private boolean supportsDoubleJump(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
    }

    private void cleanupStatuses(long now) {
        this.activeMarks.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        this.activeInfections.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        this.mirrorSequences.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        this.mirrorCooldownUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.markCooldownUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.infectionCooldownUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.mirrorStates.entrySet().removeIf(entry -> entry.getValue().activeUntil() <= now);
        for (UUID playerId : new HashSet<>(this.mirrorBossBars.keySet())) {
            if (!this.mirrorStates.containsKey(playerId)
                    && !this.mirrorSequences.containsKey(playerId)
                    && !this.mirrorCooldownUntil.containsKey(playerId)) {
                removeMirrorBossBar(playerId);
            }
        }
        for (UUID playerId : new HashSet<>(this.targetAbilityBossBars.keySet())) {
            if (!this.targetAbilityActiveDisplays.containsKey(playerId) && !this.targetAbilityCooldownDisplays.containsKey(playerId)) {
                removeTargetAbilityBossBar(playerId);
            }
        }
    }

    private record AppliedStatus(UUID ownerId, long expiresAt, double damageBonusPercent) {
    }

    private record SneakSequence(int count, long expiresAt) {
    }

    private record MirrorPainState(long activeUntil, int totalDurationSeconds, double reflectDamage, double knockbackMultiplier) {
    }

    private record TargetAbilityActiveDisplay(BonusType type, String targetName, long expiresAt, int totalDurationSeconds,
                                              long cooldownUntil, int totalCooldownSeconds) {
    }

    private record TargetAbilityCooldownDisplay(BonusType type, long expiresAt, int totalCooldownSeconds) {
    }
}

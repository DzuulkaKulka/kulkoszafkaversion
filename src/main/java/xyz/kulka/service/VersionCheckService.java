package xyz.kulka.service;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import xyz.kulka.KulkoSzafka;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class VersionCheckService implements Listener {

    private static final String VERSION_URL = "https://raw.githubusercontent.com/DzuulkaKulka/kulkoszafkaversion/refs/heads/main/version.txt";

    private final KulkoSzafka plugin;
    private volatile VersionState state = VersionState.unknown();

    public VersionCheckService(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!isEnabled()) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            VersionState checked = fetchState();
            this.state = checked;
            Bukkit.getScheduler().runTask(this.plugin, () -> notifySender(this.plugin.getServer().getConsoleSender(), checked));
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!isEnabled() || !shouldNotify(player)) {
            return;
        }

        VersionState currentState = this.state;
        if (!currentState.checked()) {
            Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
                VersionState checked = fetchState();
                this.state = checked;
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    if (player.isOnline() && shouldNotify(player)) {
                        notifySender(player, checked);
                    }
                });
            });
            return;
        }

        notifySender(player, currentState);
    }

    private VersionState fetchState() {
        String currentVersion = this.plugin.getPluginMeta().getVersion();
        try {
            URI uri = URI.create(VERSION_URL);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(uri.toURL().openStream(), StandardCharsets.UTF_8))) {
                String latestVersion = reader.readLine();
                if (latestVersion == null || latestVersion.isBlank()) {
                    return VersionState.unknown();
                }

                latestVersion = latestVersion.trim();
                boolean latest = currentVersion.equalsIgnoreCase(latestVersion);
                return new VersionState(true, latest, currentVersion, latestVersion);
            }
        } catch (Exception exception) {
            return VersionState.unknown(currentVersion);
        }
    }

    private void notifySender(CommandSender sender, VersionState state) {
        if (!state.checked()) {
            this.plugin.getMessageService().send(sender, "versionCheckerUnavailable", Map.of(
                    "your_version", state.currentVersion()
            ));
            return;
        }

        if (state.latest()) {
            this.plugin.getMessageService().send(sender, "versionCheckerLatest", Map.of(
                    "your_version", state.currentVersion(),
                    "latest_version", state.latestVersion()
            ));
            return;
        }

        this.plugin.getMessageService().send(sender, "versionCheckerOutdated", Map.of(
                "your_version", state.currentVersion(),
                "latest_version", state.latestVersion()
        ));
    }

    private boolean isEnabled() {
        YamlConfiguration configuration = this.plugin.getConfigManager().load("config.yml").configuration();
        return configuration.getBoolean("versionChecker.enabled", true);
    }

    private boolean shouldNotify(Player player) {
        YamlConfiguration configuration = this.plugin.getConfigManager().load("config.yml").configuration();
        String permission = configuration.getString("versionChecker.joinNotifyPermission", "kulkoszafka.admin");
        return player.isOp() || (permission != null && !permission.isBlank() && player.hasPermission(permission));
    }

    private record VersionState(boolean checked, boolean latest, String currentVersion, String latestVersion) {

        private static VersionState unknown() {
            return new VersionState(false, false, "", "");
        }

        private static VersionState unknown(String currentVersion) {
            return new VersionState(false, false, currentVersion, "");
        }
    }
}

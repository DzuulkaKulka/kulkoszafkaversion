package xyz.kulka.service;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.config.ConfigManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MessageService {

    private final KulkoSzafka plugin;
    private final Map<String, MessageTemplate> templates = new java.util.HashMap<>();

    public MessageService(KulkoSzafka plugin, ConfigManager configManager) {
        this.plugin = plugin;
        load(configManager);
    }

    public void reload(ConfigManager configManager) {
        load(configManager);
    }

    public void send(Player player, String key, Map<String, String> placeholders) {
        MessageTemplate template = this.templates.get(key);
        if (template == null) {
            return;
        }

        List<String> lines = formatLines(key, placeholders);
        if (lines.isEmpty()) {
            return;
        }

        switch (template.type()) {
            case CHAT -> lines.forEach(player::sendMessage);
            case ACTIONBAR -> player.sendActionBar(Component.text(lines.getFirst()));
            case TITLE -> player.showTitle(Title.title(Component.text(lines.getFirst()), Component.empty()));
            case SUBTITLE -> player.showTitle(Title.title(Component.empty(), Component.text(lines.getFirst())));
            case TITLE_SUBTITLE -> {
                String title = lines.size() > 0 ? lines.get(0) : "";
                String subtitle = lines.size() > 1 ? lines.get(1) : "";
                player.showTitle(Title.title(Component.text(title), Component.text(subtitle)));
            }
            case BOSSBAR -> showTemporaryBossBar(player, lines.getFirst(), 1.0D, template);
        }
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        if (sender instanceof Player player) {
            send(player, key, placeholders);
            return;
        }

        List<String> lines = formatLines(key, placeholders);
        lines.forEach(sender::sendMessage);
    }

    public List<String> formatLines(String key, Map<String, String> placeholders) {
        MessageTemplate template = this.templates.get(key);
        if (template == null) {
            return List.of();
        }

        List<String> result = new ArrayList<>();
        for (String line : template.lines()) {
            String formatted = line;
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                formatted = formatted.replace("{" + entry.getKey() + "}", entry.getValue());
            }
            result.add(colorize(formatted));
        }
        return result;
    }

    public BossBar createBossBar(String key, Map<String, String> placeholders, double progress) {
        MessageTemplate template = this.templates.get(key);
        if (template == null) {
            return Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
        }

        List<String> lines = formatLines(key, placeholders);
        String title = lines.isEmpty() ? "" : lines.getFirst();
        BossBar bossBar = Bukkit.createBossBar(title, template.barColor(), template.barStyle());
        bossBar.setProgress(Math.max(0.0D, Math.min(1.0D, progress)));
        return bossBar;
    }

    public void updateBossBar(BossBar bossBar, String key, Map<String, String> placeholders, double progress) {
        MessageTemplate template = this.templates.get(key);
        List<String> lines = formatLines(key, placeholders);
        bossBar.setTitle(lines.isEmpty() ? "" : lines.getFirst());
        bossBar.setProgress(Math.max(0.0D, Math.min(1.0D, progress)));
        if (template != null) {
            bossBar.setColor(template.barColor());
            bossBar.setStyle(template.barStyle());
        }
    }

    private void load(ConfigManager configManager) {
        this.templates.clear();
        loadTemplates(configManager.load("messages.yml").configuration());
        loadTemplatesFromDirectory(new File(this.plugin.getDataFolder(), "costumes"));
        loadTemplatesFromDirectory(new File(this.plugin.getDataFolder(), "pets"));
    }

    private void loadTemplatesFromDirectory(File directory) {
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
            ConfigurationSection messagesSection = configuration.getConfigurationSection("messages");
            if (messagesSection != null) {
                loadTemplates(messagesSection);
            }
        }
    }

    private void loadTemplates(ConfigurationSection root) {
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }

            MessageType type = parseType(section.getString("type", "CHAT"));
            List<String> lines = readLines(section);
            int durationTicks = section.getInt("durationTicks", 60);
            BarColor barColor = parseBarColor(section.getString("barColor", "PURPLE"));
            BarStyle barStyle = parseBarStyle(section.getString("barStyle", "SOLID"));
            this.templates.put(key, new MessageTemplate(type, lines, durationTicks, barColor, barStyle));
        }
    }

    private List<String> readLines(ConfigurationSection section) {
        Object raw = section.get("message");
        if (raw instanceof String text) {
            return List.of(text);
        }
        if (raw instanceof List<?> list) {
            return list.stream().filter(String.class::isInstance).map(String.class::cast).toList();
        }
        return List.of();
    }

    private MessageType parseType(String rawType) {
        try {
            return MessageType.valueOf(rawType.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return MessageType.CHAT;
        }
    }

    private BarColor parseBarColor(String rawColor) {
        try {
            return BarColor.valueOf(rawColor.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return BarColor.PURPLE;
        }
    }

    private BarStyle parseBarStyle(String rawStyle) {
        try {
            return BarStyle.valueOf(rawStyle.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return BarStyle.SOLID;
        }
    }

    private void showTemporaryBossBar(Player player, String title, double progress, MessageTemplate template) {
        BossBar bossBar = Bukkit.createBossBar(title, template.barColor(), template.barStyle());
        bossBar.setProgress(Math.max(0.0D, Math.min(1.0D, progress)));
        bossBar.addPlayer(player);
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            bossBar.removeAll();
            bossBar.setVisible(false);
        }, Math.max(1L, template.durationTicks()));
    }

    private String colorize(String text) {
        return text.replace('&', '\u00A7');
    }

    private enum MessageType {
        CHAT,
        ACTIONBAR,
        TITLE,
        SUBTITLE,
        TITLE_SUBTITLE,
        BOSSBAR
    }

    private record MessageTemplate(
            MessageType type,
            List<String> lines,
            int durationTicks,
            BarColor barColor,
            BarStyle barStyle
    ) {
    }
}

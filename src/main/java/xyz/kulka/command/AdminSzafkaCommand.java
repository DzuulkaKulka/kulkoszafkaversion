package xyz.kulka.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.CosmeticDefinition;
import xyz.kulka.equipment.CosmeticKind;
import xyz.kulka.util.DurationParser;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class AdminSzafkaCommand implements BasicCommand {

    private static final List<String> DURATION_SUGGESTIONS = List.of(
            "1h",
            "12h",
            "1d",
            "7d",
            "14d",
            "30d",
            "INFINITY"
    );

    private final KulkoSzafka plugin;

    public AdminSzafkaCommand(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(@NotNull CommandSourceStack commandSourceStack, @NotNull String[] args) {
        execute(commandSourceStack.getSender(), args);
    }

    public void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("kulkoszafka.admin")) {
            this.plugin.getMessageService().send(sender, "adminSzafkaNoPermission", Map.of());
            return;
        }

        if (args.length == 0) {
            this.plugin.getMessageService().send(sender, "adminSzafkaUsageGeneral", Map.of());
            return;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            this.plugin.getCosmeticRegistry().reload();
            this.plugin.getCosmeticPowerService().reload(this.plugin.getConfigManager());
            this.plugin.getMessageService().reload(this.plugin.getConfigManager());
            this.plugin.getMessageService().send(sender, "adminSzafkaReloaded", Map.of());
            return;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("panel")) {
            if (!(sender instanceof Player player)) {
                this.plugin.getMessageService().send(sender, "commandOnlyPlayer", Map.of());
                return;
            }
            this.plugin.getAdminPanelGui().open(player);
            return;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("player")) {
            if (!(sender instanceof Player admin)) {
                this.plugin.getMessageService().send(sender, "commandOnlyPlayer", Map.of());
                return;
            }

            Player target = this.plugin.getServer().getPlayerExact(args[1]);
            if (target == null) {
                this.plugin.getMessageService().send(sender, "adminSzafkaPlayerOffline", Map.of(
                        "player", args[1]
                ));
                return;
            }

            this.plugin.getAdminWardrobeGui().open(admin, target);
            return;
        }

        if (args.length != 5 || !args[0].equalsIgnoreCase("give")) {
            if (!args[0].equalsIgnoreCase("give")) {
                this.plugin.getMessageService().send(sender, "adminSzafkaUsageGeneral", Map.of());
                return;
            }
            this.plugin.getMessageService().send(sender, "adminSzafkaGiveUsage", Map.of());
            this.plugin.getMessageService().send(sender, "adminSzafkaTimeUsage", Map.of());
            return;
        }

        CosmeticKind kind = parseKind(args[1]);
        if (kind == null) {
            this.plugin.getMessageService().send(sender, "adminSzafkaInvalidKind", Map.of());
            return;
        }

        CosmeticDefinition definition = this.plugin.getCosmeticRegistry().find(kind, args[2]);
        if (definition == null) {
            this.plugin.getMessageService().send(sender, "adminSzafkaCosmeticNotFound", Map.of(
                    "id", args[2]
            ));
            return;
        }

        Player target = this.plugin.getServer().getPlayerExact(args[4]);
        if (target == null) {
            this.plugin.getMessageService().send(sender, "adminSzafkaPlayerOffline", Map.of(
                    "player", args[4]
            ));
            return;
        }

        long duration;
        try {
            duration = DurationParser.parseToMillis(args[3]);
        } catch (IllegalArgumentException exception) {
            this.plugin.getMessageService().send(sender, "adminSzafkaInvalidDuration", Map.of(
                    "input", args[3]
            ));
            return;
        }

        target.getInventory().addItem(this.plugin.getCosmeticItemService().create(kind, definition, duration));
        this.plugin.getMessageService().send(sender, "adminSzafkaGiven", Map.of(
                "kind", kind.name().toLowerCase(Locale.ROOT),
                "id", definition.id(),
                "player", target.getName()
        ));
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack commandSourceStack, @NotNull String[] args) {
        return suggest(args);
    }

    public @NotNull Collection<String> suggest(@NotNull String[] args) {
        if (args.length == 1) {
            return filterByPrefix(List.of("give", "reload", "panel", "player"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("player")) {
            return filterByPrefix(
                    this.plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList(),
                    args[1]
            );
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return filterByPrefix(List.of("pet", "costume"), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            CosmeticKind kind = parseKind(args[1]);
            if (kind == null) {
                return Collections.emptyList();
            }
            return filterByPrefix(this.plugin.getCosmeticRegistry().getIds(kind), args[2]);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("give")) {
            return filterByPrefix(DURATION_SUGGESTIONS, args[3]);
        }
        if (args.length == 5 && args[0].equalsIgnoreCase("give")) {
            return filterByPrefix(
                    this.plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList(),
                    args[4]
            );
        }
        return Collections.emptyList();
    }

    @Override
    public boolean canUse(@NotNull CommandSender sender) {
        return sender.hasPermission("kulkoszafka.admin");
    }

    @Override
    public String permission() {
        return "kulkoszafka.admin";
    }

    private CosmeticKind parseKind(String input) {
        return switch (input.toLowerCase(Locale.ROOT)) {
            case "pet", "pets" -> CosmeticKind.PET;
            case "costume", "costumes", "kostium", "kostiumy" -> CosmeticKind.COSTUME;
            default -> null;
        };
    }

    private Collection<String> filterByPrefix(Collection<String> values, String input) {
        String normalizedInput = input.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(normalizedInput))
                .collect(Collectors.toList());
    }
}

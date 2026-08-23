package xyz.kulka.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import xyz.kulka.KulkoSzafka;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

public final class SzafkaCommand implements BasicCommand {

    private final KulkoSzafka plugin;

    public SzafkaCommand(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(@NotNull CommandSourceStack commandSourceStack, @NotNull String[] args) {
        execute(commandSourceStack.getSender(), args);
    }

    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.plugin.getMessageService().send(sender, "commandOnlyPlayer", Map.of());
            return;
        }

        this.plugin.getWardrobeGui().open(player);
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack commandSourceStack, @NotNull String[] args) {
        return suggest(args);
    }

    public @NotNull Collection<String> suggest(@NotNull String[] args) {
        return Collections.emptyList();
    }

    @Override
    public boolean canUse(@NotNull CommandSender sender) {
        return true;
    }

    @Override
    public String permission() {
        return "";
    }
}

package net.geforce.securitycraft.commands;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.items.SecurityItemType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Handler for /givekeycard <player> <level 1-5>.
 */
public class GiveKeycardCommand implements CommandExecutor, TabCompleter {

    private final SecurityCraftPaper plugin;

    public GiveKeycardCommand(SecurityCraftPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("securitycraft.admin.give")) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>No permission.</red>"));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Usage: /givekeycard <player> <1-5></red>"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Player not found: " + args[0] + "</red>"));
            return true;
        }

        int level;
        try {
            level = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Level must be 1 to 5.</red>"));
            return true;
        }

        SecurityItemType type = switch (level) {
            case 1 -> SecurityItemType.KEYCARD_LV1;
            case 2 -> SecurityItemType.KEYCARD_LV2;
            case 3 -> SecurityItemType.KEYCARD_LV3;
            case 4 -> SecurityItemType.KEYCARD_LV4;
            case 5 -> SecurityItemType.KEYCARD_LV5;
            default -> null;
        };

        if (type == null) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Level must be between 1 and 5.</red>"));
            return true;
        }

        target.getInventory().addItem(plugin.getItemFactory().createItem(type, 1));
        target.sendMessage(MiniMessage.miniMessage().deserialize(
                "<green>✔ Received <aqua>" + type.getDisplayName() + "</aqua>!</green>"));
        if (!target.equals(sender)) {
            sender.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Gave " + type.getDisplayName() + " to " + target.getName() + ".</green>"));
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[0].toLowerCase())) out.add(p.getName());
            }
        } else if (args.length == 2) {
            out.addAll(Arrays.asList("1", "2", "3", "4", "5"));
        }
        return out;
    }
}

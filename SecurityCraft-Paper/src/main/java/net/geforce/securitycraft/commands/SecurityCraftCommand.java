package net.geforce.securitycraft.commands;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.items.SecurityItemType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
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
 * Full command & tab-completion handler for /securitycraft (/sc, /sec).
 */
public class SecurityCraftCommand implements CommandExecutor, TabCompleter {

    private final SecurityCraftPaper plugin;

    public SecurityCraftCommand(SecurityCraftPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {

        // Running "/sc" with no args opens the Catalog GUI directly on Java or Bedrock!
        if (args.length == 0 || args[0].equalsIgnoreCase("menu") || args[0].equalsIgnoreCase("catalog")) {
            if (sender instanceof Player player) {
                plugin.getMenuGui().openCatalog(player, null);
                return true;
            }
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "help" -> {
                sendHelp(sender);
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("securitycraft.admin.reload")) {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>No permission.</red>"));
                    return true;
                }
                plugin.reloadConfig();
                plugin.getBlockDataManager().loadAll();
                plugin.getItemFactory().registerRecipes();
                for (Player online : Bukkit.getOnlinePlayers()) {
                    plugin.getPlayerInventoryListener().syncPlayerRealInventory(online, false);
                }
                sender.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ SecurityCraft configurations, blocks, and all 45 recipes reloaded!</green>"));
                return true;
            }
            case "book", "manual" -> {
                if (!(sender instanceof Player player)) return true;
                player.getInventory().addItem(plugin.getItemFactory().createItem(SecurityItemType.SECURITYCRAFT_MANUAL, 1));
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ Given <aqua>SecurityCraft Manual</aqua>! Right-click it anytime to open the blocks menu.</green>"));
                return true;
            }
            case "kit" -> {
                if (!(sender instanceof Player player)) return true;
                if (!player.hasPermission("securitycraft.admin.give") && player.getGameMode() != GameMode.CREATIVE) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize("<red>No permission (or switch to Creative Mode).</red>"));
                    return true;
                }
                plugin.getMenuGui().giveCreativeKit(player);
                return true;
            }
            case "recipe" -> {
                if (!(sender instanceof Player player)) return true;
                if (args.length < 2) {
                    plugin.getMenuGui().openRecipeViewer(player, SecurityItemType.KEYPAD);
                    return true;
                }
                SecurityItemType type = SecurityItemType.fromId(args[1]);
                if (type == null) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>Unknown item '<gold>" + args[1] + "</gold>'. Run <yellow>/sc</yellow> to browse all 45 items!</red>"));
                    return true;
                }
                plugin.getMenuGui().openRecipeViewer(player, type);
                return true;
            }
            case "cctv" -> {
                if (!(sender instanceof Player player)) return true;
                plugin.getMenuGui().openCameraMonitor(player);
                return true;
            }
            case "camnv" -> {
                if (!(sender instanceof Player player)) return true;
                if (!plugin.getBlockDataManager().isInCameraView(player)) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<yellow>Enter a CCTV camera feed first with a Camera Monitor or <gold>/sc cctv</gold>!</yellow>"));
                    return true;
                }
                plugin.getBlockDataManager().toggleCameraNightVision(player);
                return true;
            }
            case "camname" -> {
                if (!(sender instanceof Player player)) return true;
                if (args.length < 2) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>Look at your Security Camera and run: /sc camname <label></red>"));
                    return true;
                }
                Block targetBlock = player.getTargetBlockExact(6);
                SecurityBlockData data = plugin.getBlockDataManager().getBlockData(targetBlock);
                if (data == null || data.getType() != SecurityItemType.SECURITY_CAMERA
                        || !data.getOwnerUuid().equals(player.getUniqueId())) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>✘ Look directly at one of YOUR Security Cameras (within 6 blocks).</red>"));
                    return true;
                }
                String camName = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                plugin.getBlockDataManager().setCameraLabel(targetBlock, camName);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ Renamed CCTV Camera to <aqua>" + camName + "</aqua>!</green>"));
                return true;
            }
            case "status", "client" -> {
                var compat = plugin.getClientCompatManager();
                sender.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<aqua>==== <bold>SecurityCraft Crossplay Compatibility</bold> ====</aqua>\n" +
                        "<gray>• Bedrock NetherNet (GeyserMC):</gray> " + (compat.isGeyserActive() ? "<green>ACTIVE</green>" : "<yellow>Standby (install Geyser-Spigot)</yellow>") + "\n" +
                        "<gray>• ViaVersion Cross-Version:</gray> " + (compat.isViaVersionActive() ? "<green>ACTIVE</green>" : "<yellow>Standby (install ViaVersion)</yellow>") + "\n" +
                        "<gray>• ViaBackwards Legacy Support:</gray> " + (compat.isViaBackwardsActive() ? "<green>ACTIVE</green>" : "<yellow>Standby</yellow>") + "\n" +
                        "<gray>• Modded Client Recipe Sync:</gray> <green>ACTIVE (JEI / REI / EMI + Vanilla Crafting)</green>"
                ));
                if (sender instanceof Player p) {
                    p.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<gray>• Your Client:</gray> <aqua>" + compat.describeClient(p) + "</aqua>"));
                }
                return true;
            }
            case "pack", "texture", "textures", "resourcepack" -> {
                var compat = plugin.getClientCompatManager();
                boolean geyserInstalled = compat.installGeyserPackAndMappings();
                sender.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<aqua>==== <bold>SecurityCraft Forge-Style Crossplay Resource Pack</bold> ====</aqua>\n" +
                        "<gray>• Java & ViaVersion (1.14–26.x):</gray> Load <gold>SecurityCraft-Java-ViaVer-Pack.zip</gold> locally or set <yellow>resource-pack.url</yellow> in config.yml!\n" +
                        "<gray>• Bedrock (GeyserMC / NetherNet):</gray> " + (geyserInstalled
                                ? "<green>AUTO-INSTALLED</green> into <aqua>plugins/Geyser-Spigot/packs & custom_mappings</aqua>!"
                                : "<yellow>Load SecurityCraft-Bedrock-Pack.mcpack (or install Geyser-Spigot for auto-sync)</yellow>") + "\n" +
                        "<gray>• Vanilla items stay untouched:</gray> All 45 SecurityCraft textures use <aqua>CustomModelData 1001–1059</aqua>."
                ));
                return true;
            }
            case "list" -> {
                int count = plugin.getBlockDataManager().getAllBlocks().size();
                sender.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<aqua>[SecurityCraft]</aqua> Currently tracking <gold>" + count + "</gold> protected blocks/devices on this server."));
                return true;
            }
            case "radius", "baseradius" -> {
                if (args.length < 2) {
                    int r = plugin.getBlockDataManager().getBaseProtectionRadius();
                    sender.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<aqua>[SecurityCraft]</aqua> Current Base Protection Radius: <gold>" + r + " blocks</gold> "
                                    + (r == 0 ? "<red>(DISABLED)</red>" : "<green>(ACTIVE — strangers cannot break/place/explode blocks inside)</green>")));
                    return true;
                }
                if (!sender.hasPermission("securitycraft.admin.reload")) {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>No permission.</red>"));
                    return true;
                }
                try {
                    int nextRadius = Math.max(0, Math.min(64, Integer.parseInt(args[1])));
                    plugin.getConfig().set("base-protection.radius", nextRadius);
                    plugin.saveConfig();
                    sender.sendMessage(MiniMessage.miniMessage().deserialize(
                            nextRadius == 0
                                    ? "<yellow>✔ Base perimeter protection radius set to <gold>0</gold> (Disabled).</yellow>"
                                    : "<green>✔ Base protection radius updated to <gold>" + nextRadius + " blocks</gold>! Unauthorized players cannot break/place/explode blocks within " + nextRadius + " blocks of any base entrance.</green>"));
                } catch (NumberFormatException e) {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Usage: /sc radius <0-64></red>"));
                }
                return true;
            }
            case "give" -> {
                if (!sender.hasPermission("securitycraft.admin.give")) {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>No permission.</red>"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>Usage: /sc give <item|all> [amount] [player]</red>"));
                    return true;
                }
                Player target;
                if (args.length >= 4) {
                    target = Bukkit.getPlayer(args[3]);
                    if (target == null) {
                        sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Player not found.</red>"));
                        return true;
                    }
                } else if (sender instanceof Player p) {
                    target = p;
                } else {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize("<red>Specify a player from console.</red>"));
                    return true;
                }

                if (args[1].equalsIgnoreCase("all")) {
                    for (SecurityItemType t : SecurityItemType.values()) {
                        target.getInventory().addItem(plugin.getItemFactory().createItem(t, 1));
                    }
                    target.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<green>✔ Added all " + SecurityItemType.values().length + " SecurityCraft items/blocks to your inventory!</green>"));
                    return true;
                }

                SecurityItemType type = SecurityItemType.fromId(args[1]);
                if (type == null) {
                    sender.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>Unknown item '<gold>" + args[1] + "</gold>'. Run <yellow>/sc menu</yellow> to browse all items!</red>"));
                    return true;
                }

                int amount = 1;
                if (args.length >= 3) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
                    } catch (NumberFormatException ignored) {}
                }

                target.getInventory().addItem(plugin.getItemFactory().createItem(type, amount));
                target.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ Given " + amount + "x <aqua>" + type.getDisplayName() + "</aqua>.</green>"));
                return true;
            }
            case "whitelist" -> {
                if (!(sender instanceof Player player)) return true;
                if (args.length < 3) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>Look at your SecurityCraft block and run: /sc whitelist <add|remove> <player></red>"));
                    return true;
                }
                Block targetBlock = player.getTargetBlockExact(6);
                SecurityBlockData data = plugin.getBlockDataManager().resolveDoorData(targetBlock);
                if (data == null || !data.getOwnerUuid().equals(player.getUniqueId())) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>✘ Look directly at one of YOUR SecurityCraft blocks (within 6 blocks).</red>"));
                    return true;
                }
                var friend = Bukkit.getOfflinePlayer(args[2]);
                if (args[1].equalsIgnoreCase("add")) {
                    data.getWhitelist().add(friend.getUniqueId());
                    plugin.getBlockDataManager().saveAll();
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<green>✔ Added <gold>" + args[2] + "</gold> to whitelist!</green> <gray>(Unlocked for them; still <red>LOCKED</red> for strangers.)</gray>"));
                    if (friend.isOnline() && friend.getPlayer() != null && !friend.getUniqueId().equals(player.getUniqueId())) {
                        friend.getPlayer().sendMessage(MiniMessage.miniMessage().deserialize(
                                "<green>🔓 You were whitelisted by <gold>" + player.getName() + "</gold> on a <aqua>"
                                        + data.getType().getDisplayName() + "</aqua>! Unlocked for you (still <red>LOCKED</red> for strangers).</green>"));
                    }
                } else if (args[1].equalsIgnoreCase("remove")) {
                    data.getWhitelist().remove(friend.getUniqueId());
                    plugin.getBlockDataManager().saveAll();
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<yellow>Removed <gold>" + args[2] + "</gold> from block whitelist.</yellow>"));
                }
                return true;
            }
            default -> {
                sendHelp(sender);
                return true;
            }
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(MiniMessage.miniMessage().deserialize(
                "<aqua>==== <bold>SecurityCraft for PaperMC (Java & Bedrock)</bold> ====</aqua>\n" +
                "<yellow>/sc</yellow> - Open interactive SecurityCraft Catalog GUI\n" +
                "<yellow>/sc cctv</yellow> - Open CCTV Control Room to view live camera feeds\n" +
                "<yellow>/sc camname <label></yellow> - Name the Security Camera you are looking at\n" +
                "<yellow>/sc camnv</yellow> - Toggle Night Vision inside CCTV feed\n" +
                "<yellow>/sc recipe <item></yellow> - View 3x3 crafting recipe & craft item\n" +
                "<yellow>/sc kit</yellow> - Add 9 essential blocks & tools to your real inventory\n" +
                "<yellow>/sc give <item|all> [amount]</yellow> - Give any SecurityCraft block or tool\n" +
                "<yellow>/sc book</yellow> - Get the SecurityCraft Manual\n" +
                "<yellow>/sc whitelist <add|remove> <player></yellow> - Trust a player on looked-at block\n" +
                "<yellow>/sc status</yellow> - Check ViaVersion, Modded Client & Bedrock NetherNet status\n" +
                "<yellow>/sc pack</yellow> - View & sync Forge-style Java / ViaVersion / Bedrock texture packs\n" +
                "<yellow>/sc list</yellow> - Show registered blocks count\n" +
                "<yellow>/sc radius [0-64]</yellow> - View or set base break-protection radius in blocks\n" +
                "<yellow>/sc reload</yellow> - Reload config & recipes"
        ));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : Arrays.asList("menu", "cctv", "camname", "camnv", "recipe", "kit", "give", "book", "whitelist", "radius", "status", "pack", "list", "reload", "help")) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("recipe"))) {
            String prefix = args[1].toLowerCase();
            if (args[0].equalsIgnoreCase("give") && "all".startsWith(prefix)) out.add("all");
            for (SecurityItemType t : SecurityItemType.values()) {
                if (t.getId().startsWith(prefix)) out.add(t.getId());
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("whitelist")) {
            for (String s : Arrays.asList("add", "remove")) {
                if (s.startsWith(args[1].toLowerCase())) out.add(s);
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("whitelist")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) out.add(p.getName());
            }
        }
        return out;
    }
}

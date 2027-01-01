package net.geforce.securitycraft.compat;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cross-version (ViaVersion / ViaBackwards / ViaRewind), Modded Client (Forge / NeoForge / Fabric / Quilt),
 * and Bedrock NetherNet (GeyserMC) compatibility bridge — purely server-side on PaperMC!
 */
public class ClientCompatManager implements Listener, PluginMessageListener {

    private final SecurityCraftPaper plugin;
    private final Map<UUID, String> clientBrands = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> registeredChannels = new ConcurrentHashMap<>();

    private boolean viaPresent;
    private Object viaApiInstance;
    private Method viaGetPlayerVersionMethod;

    public ClientCompatManager(SecurityCraftPaper plugin) {
        this.plugin = plugin;
        initViaVersionHook();
        registerBrandChannels();
        installGeyserPackAndMappings();
    }

    public boolean installGeyserPackAndMappings() {
        if (!plugin.getConfig().getBoolean("compatibility.auto-install-geyser-pack", true)) {
            return false;
        }
        File pluginsDir = plugin.getDataFolder().getParentFile();
        if (pluginsDir == null) return false;
        File geyserDir = new File(pluginsDir, "Geyser-Spigot");
        if (!geyserDir.exists() || !geyserDir.isDirectory()) {
            return false;
        }
        try {
            File mappingsDir = new File(geyserDir, "custom_mappings");
            File packsDir = new File(geyserDir, "packs");
            mappingsDir.mkdirs();
            packsDir.mkdirs();

            copyBundledResource("geyser_securitycraft_items.json",
                    new File(mappingsDir, "securitycraft_items.json").toPath());
            copyBundledResource("SecurityCraft-Bedrock-Pack.mcpack",
                    new File(packsDir, "SecurityCraft-Bedrock-Pack.mcpack").toPath());

            plugin.getLogger().info("Installed Forge-style Bedrock .mcpack & Geyser custom_mappings into plugins/Geyser-Spigot/!");
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("Could not auto-install Geyser pack/mappings: " + t.getMessage());
            return false;
        }
    }

    private void copyBundledResource(String resourceName, Path destination) throws Exception {
        try (InputStream in = plugin.getResource(resourceName)) {
            if (in != null) {
                Files.copy(in, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    public void applyJavaResourcePackIfConfigured(Player player) {
        if (player == null || !player.isOnline()) return;
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            return; // Bedrock uses Geyser's .mcpack automatically
        }
        if (!plugin.getConfig().getBoolean("resource-pack.enabled", false)) return;
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        if (url.isEmpty()) return;
        try {
            if (getProtocolVersion(player) < 393) return; // CustomModelData requires 1.14+ (or pack ignores cleanly)
            player.setResourcePack(url, null,
                    MiniMessage.miniMessage().deserialize(
                            plugin.getConfig().getString("resource-pack.prompt",
                                    "<aqua>SecurityCraft Forge-Style Textures (Java & ViaVersion)</aqua>")),
                    false);
        } catch (Throwable ignored) {}
    }

    private void initViaVersionHook() {
        if (!plugin.getConfig().getBoolean("compatibility.enable-viaversion-bridge", true)) {
            this.viaPresent = false;
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("ViaVersion")) {
            this.viaPresent = false;
            return;
        }
        try {
            Class<?> viaClass = Class.forName("com.viaversion.viaversion.api.Via");
            Method getApi = viaClass.getMethod("getAPI");
            this.viaApiInstance = getApi.invoke(null);
            this.viaGetPlayerVersionMethod = this.viaApiInstance.getClass().getMethod("getPlayerVersion", UUID.class);
            this.viaPresent = true;
            plugin.getLogger().info("ViaVersion API detected! Cross-version protocol compatibility active (1.8 - 26.x).");
        } catch (Throwable t) {
            this.viaPresent = false;
            plugin.getLogger().warning("ViaVersion detected, using Paper fallback protocol detection (" + t.getMessage() + ").");
        }
    }

    private void registerBrandChannels() {
        try {
            var messenger = Bukkit.getMessenger();
            messenger.registerIncomingPluginChannel(plugin, "minecraft:brand", this);
        } catch (Throwable ignored) {}
        try {
            var messenger = Bukkit.getMessenger();
            messenger.registerIncomingPluginChannel(plugin, "MC|Brand", this);
        } catch (Throwable ignored) {}
    }

    public void unregister() {
        try {
            Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin);
        } catch (Throwable ignored) {}
        clientBrands.clear();
        registeredChannels.clear();
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!channel.equals("minecraft:brand") && !channel.equals("MC|Brand")) return;
        String brand = decodeBrand(message);
        if (!brand.isEmpty()) {
            clientBrands.put(player.getUniqueId(), brand);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChannelRegister(PlayerRegisterChannelEvent event) {
        String ch = event.getChannel().toLowerCase(Locale.ROOT);
        UUID uuid = event.getPlayer().getUniqueId();
        registeredChannels.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet()).add(ch);

        // Notify players joining with modded clients (Forge/NeoForge/Fabric/SecurityCraft mod)
        if (plugin.getConfig().getBoolean("compatibility.enable-modded-client-support", true)
                && ch.startsWith("securitycraft")) {
            event.getPlayer().sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua>[SecurityCraft]</aqua> <green>Modded client detected! This PaperMC server handles all 45 SecurityCraft blocks server-side — craft via <gold>JEI/REI/EMI</gold> or run <yellow>/sc</yellow>!</green>"));
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        clientBrands.remove(event.getPlayer().getUniqueId());
        registeredChannels.remove(event.getPlayer().getUniqueId());
    }

    public int getProtocolVersion(Player player) {
        if (viaPresent && viaApiInstance != null && viaGetPlayerVersionMethod != null) {
            try {
                Object res = viaGetPlayerVersionMethod.invoke(viaApiInstance, player.getUniqueId());
                if (res instanceof Integer ver && ver > 0) {
                    return ver;
                }
            } catch (Throwable ignored) {}
        }
        try {
            return player.getProtocolVersion();
        } catch (Throwable ignored) {
            return 765;
        }
    }

    public boolean supportsRecipeBookPackets(Player player) {
        // 1.13+ (protocol >= 393) reliably supports Recipe Book unlock packets across ViaVersion
        return getProtocolVersion(player) >= 393;
    }

    public String getClientBrand(Player player) {
        String brand = clientBrands.get(player.getUniqueId());
        if (brand != null && !brand.isEmpty()) {
            return brand;
        }
        try {
            String bukkitBrand = player.getClientBrandName();
            if (bukkitBrand != null && !bukkitBrand.isEmpty()) {
                return bukkitBrand;
            }
        } catch (Throwable ignored) {}
        return "vanilla";
    }

    public boolean isModdedClient(Player player) {
        String b = getClientBrand(player).toLowerCase(Locale.ROOT);
        if (b.contains("fabric") || b.contains("forge") || b.contains("neoforge")
                || b.contains("quilt") || b.contains("optifine") || b.contains("lunar")
                || b.contains("badlion") || b.contains("feather")) {
            return true;
        }
        Set<String> chans = registeredChannels.getOrDefault(player.getUniqueId(), Collections.emptySet());
        for (String c : chans) {
            if (c.startsWith("fml") || c.startsWith("forge") || c.startsWith("neoforge")
                    || c.startsWith("fabric") || c.startsWith("jei") || c.startsWith("rei")
                    || c.startsWith("emi") || c.startsWith("securitycraft")) {
                return true;
            }
        }
        return false;
    }

    public String describeClient(Player player) {
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            return "Bedrock Edition (GeyserMC • NetherNet)";
        }
        int proto = getProtocolVersion(player);
        String verLabel = formatProtocolName(proto);
        String brand = getClientBrand(player);
        if (isModdedClient(player)) {
            return "Modded Java (" + brand + " • " + verLabel + ")";
        }
        if (viaPresent) {
            return "Java Edition (ViaVersion • " + verLabel + ")";
        }
        return "Java Edition (" + brand + " • " + verLabel + ")";
    }

    public boolean isViaVersionActive() {
        return viaPresent || Bukkit.getPluginManager().isPluginEnabled("ViaVersion");
    }

    public boolean isViaBackwardsActive() {
        return Bukkit.getPluginManager().isPluginEnabled("ViaBackwards");
    }

    public boolean isGeyserActive() {
        return plugin.getBedrockBridge() != null || Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot");
    }

    private String decodeBrand(byte[] data) {
        if (data == null || data.length == 0) return "";
        try {
            // Minecraft prefixes brand string with a VarInt length byte
            int offset = (data.length > 1 && data[0] > 0 && data[0] < data.length) ? 1 : 0;
            return new String(data, offset, data.length - offset, StandardCharsets.UTF_8)
                    .replaceAll("[\\p{Cntrl}]", "")
                    .trim();
        } catch (Throwable t) {
            return "";
        }
    }

    public static String formatProtocolName(int proto) {
        return switch (proto) {
            case 47 -> "1.8.x";
            case 340 -> "1.12.2";
            case 498 -> "1.14.4";
            case 578 -> "1.15.2";
            case 754 -> "1.16.5";
            case 756 -> "1.17.1";
            case 758 -> "1.18.2";
            case 760 -> "1.19.2";
            case 762 -> "1.19.4";
            case 763 -> "1.20.1";
            case 764 -> "1.20.2";
            case 765 -> "1.20.4";
            case 766 -> "1.20.6";
            case 767 -> "1.21/1.21.1";
            case 768 -> "1.21.3";
            case 769 -> "1.21.4";
            case 770 -> "1.21.5+";
            default -> "Protocol " + proto;
        };
    }
}

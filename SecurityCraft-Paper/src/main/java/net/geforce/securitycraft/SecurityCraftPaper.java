package net.geforce.securitycraft;

import net.geforce.securitycraft.commands.GiveKeycardCommand;
import net.geforce.securitycraft.commands.SecurityCraftCommand;
import net.geforce.securitycraft.compat.ClientCompatManager;
import net.geforce.securitycraft.data.BlockDataManager;
import net.geforce.securitycraft.data.BlockDisplayManager;
import net.geforce.securitycraft.geyser.BedrockBridge;
import net.geforce.securitycraft.geyser.GeyserFormHook;
import net.geforce.securitycraft.gui.SecurityMenuGui;
import net.geforce.securitycraft.items.SecurityItemFactory;
import net.geforce.securitycraft.items.SecurityItemType;
import net.geforce.securitycraft.listeners.BlockLifecycleListener;
import net.geforce.securitycraft.listeners.PlayerInventoryListener;
import net.geforce.securitycraft.listeners.SecurityInteractListener;
import net.geforce.securitycraft.listeners.TrapAndSensorListener;
import net.geforce.securitycraft.tasks.SecurityTickTask;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main PaperMC entry point for SecurityCraft (Java & Bedrock Crossplay Edition).
 * PlugMan-safe: cleanly unregisters recipes, restores camera spectators, and flushes persistence.
 */
public final class SecurityCraftPaper extends JavaPlugin {

    private static SecurityCraftPaper instance;
    private SecurityItemFactory itemFactory;
    private BlockDataManager blockDataManager;
    private SecurityMenuGui menuGui;
    private BedrockBridge bedrockBridge;
    private SecurityTickTask tickTask;
    private PlayerInventoryListener playerInventoryListener;
    private ClientCompatManager clientCompatManager;
    private BlockDisplayManager blockDisplayManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();

        getLogger().info("Initializing SecurityCraftPaper (Java + Bedrock Crossplay)...");

        // 1. Initialize item factory & register crafting recipes (PlugMan-safe)
        this.itemFactory = new SecurityItemFactory(this);
        this.itemFactory.registerRecipes();

        // 2. Initialize persistent block manager (loads blocks.yml)
        this.blockDataManager = new BlockDataManager(this);

        // 3. Initialize unified Java/Bedrock Menu GUI controller
        this.menuGui = new SecurityMenuGui(this);

        // 4. Safely bind GeyserMC (NetherNet + Cumulus) if present & enabled
        if (Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot")
                && getConfig().getBoolean("settings.enable-geyser-forms", true)) {
            try {
                this.bedrockBridge = new GeyserFormHook(this);
                getLogger().info("Geyser-Spigot detected! Native Bedrock Form UIs enabled (NetherNet WebRTC compatible).");
            } catch (Throwable t) {
                getLogger().warning("Could not hook Geyser-Spigot API (" + t.getMessage() + "). Falling back to Chest GUIs.");
                this.bedrockBridge = null;
            }
        } else {
            getLogger().info("Running in pure PaperMC mode (Java/Modded Chest GUIs active; GeyserMC NetherNet ready when installed).");
        }

        // 5. Initialize ViaVersion + Modded Client compatibility bridge
        this.clientCompatManager = new ClientCompatManager(this);

        // 6. Initialize 3D Placed-Block Visual Overlays (Java & ViaVersion 1.19.4+)
        this.blockDisplayManager = new BlockDisplayManager(this);

        // 7. Register Event Listeners
        this.playerInventoryListener = new PlayerInventoryListener(this);
        var pm = getServer().getPluginManager();
        pm.registerEvents(new BlockLifecycleListener(this), this);
        pm.registerEvents(new SecurityInteractListener(this), this);
        pm.registerEvents(new TrapAndSensorListener(this), this);
        pm.registerEvents(this.playerInventoryListener, this);
        pm.registerEvents(this.clientCompatManager, this);
        pm.registerEvents(this.blockDisplayManager, this);
        this.blockDisplayManager.initializeAllLoadedDisplays();

        // Unlock all 45 crafting recipes & sync real inventory Manual for currently-online players (PlugMan-safe!)
        for (Player online : Bukkit.getOnlinePlayers()) {
            this.playerInventoryListener.syncPlayerRealInventory(online, true);
        }

        // 6. Start 2-tick Security Loop (Lasers, Alarms, Sentries, Scanners, Trophy, IMS)
        this.tickTask = new SecurityTickTask(this);
        this.tickTask.runTaskTimer(this, 10L, 2L);

        // 7. Register Commands & TabCompleters
        var scCmd = getCommand("securitycraft");
        if (scCmd != null) {
            SecurityCraftCommand handler = new SecurityCraftCommand(this);
            scCmd.setExecutor(handler);
            scCmd.setTabCompleter(handler);
        }

        var kcCmd = getCommand("givekeycard");
        if (kcCmd != null) {
            GiveKeycardCommand kcHandler = new GiveKeycardCommand(this);
            kcCmd.setExecutor(kcHandler);
            kcCmd.setTabCompleter(kcHandler);
        }

        getLogger().info("SecurityCraftPaper enabled! " + SecurityItemType.values().length + " blocks/items loaded. Run /sc to open the Catalog!");
    }

    @Override
    public void onDisable() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (blockDisplayManager != null) {
            blockDisplayManager.removeAllDisplays();
        }
        if (blockDataManager != null) {
            blockDataManager.restoreAllCameraSessions();
            blockDataManager.saveAll();
        }
        if (clientCompatManager != null) {
            clientCompatManager.unregister();
        }
        if (itemFactory != null) {
            itemFactory.unregisterRecipes();
        }
        getLogger().info("SecurityCraftPaper cleanly disabled.");
    }

    public static SecurityCraftPaper getInstance() {
        return instance;
    }

    public SecurityItemFactory getItemFactory() {
        return itemFactory;
    }

    public BlockDataManager getBlockDataManager() {
        return blockDataManager;
    }

    public SecurityMenuGui getMenuGui() {
        return menuGui;
    }

    public BedrockBridge getBedrockBridge() {
        return bedrockBridge;
    }

    public PlayerInventoryListener getPlayerInventoryListener() {
        return playerInventoryListener;
    }

    public ClientCompatManager getClientCompatManager() {
        return clientCompatManager;
    }

    public BlockDisplayManager getBlockDisplayManager() {
        return blockDisplayManager;
    }
}

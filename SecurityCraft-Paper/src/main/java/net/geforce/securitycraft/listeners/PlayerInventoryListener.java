package net.geforce.securitycraft.listeners;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.items.SecurityItemType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

/**
 * Integrates SecurityCraft directly into players' REAL Minecraft inventories:
 * 1. Unlocks all 45 SecurityCraft crafting recipes in the real Inventory Recipe Book on join & reload.
 * 2. Places the SecurityCraft Manual into players' real inventory/hotbar (for new & existing players, plus Creative Mode).
 * 3. Supports Creative Pick-Block (middle-click) on any placed SecurityCraft block.
 */
public class PlayerInventoryListener implements Listener {

    private final SecurityCraftPaper plugin;
    private final NamespacedKey starterKey;

    public PlayerInventoryListener(SecurityCraftPaper plugin) {
        this.plugin = plugin;
        this.starterKey = new NamespacedKey(plugin, "sc_starter_manual_v2");
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getBlockDataManager().isInCameraView(player) && player.getFlySpeed() <= 0.001f) {
            player.setFlySpeed(0.1f);
        }
        syncPlayerRealInventory(player, true);

        // Re-sync recipe book & optional Forge-style resource pack a few ticks post-login
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            if (plugin.getConfig().getBoolean("settings.unlock-recipes-on-join", true)) {
                discoverRecipesSafely(player);
            }
            if (plugin.getClientCompatManager() != null) {
                plugin.getClientCompatManager().applyJavaResourcePackIfConfigured(player);
            }
        }, 5L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (event.getNewGameMode() == GameMode.CREATIVE) {
            Player player = event.getPlayer();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    syncPlayerRealInventory(player, false);
                }
            }, 1L);
        }
    }

    /**
     * Unlocks all 45 recipes in the player's real Inventory Recipe Book and ensures the
     * SecurityCraft Manual sits in their real inventory/hotbar when joining or entering Creative.
     */
    public void syncPlayerRealInventory(Player player, boolean fromJoinOrReload) {
        if (plugin.getConfig().getBoolean("settings.unlock-recipes-on-join", true)) {
            discoverRecipesSafely(player);
        }

        boolean giveOnJoin = plugin.getConfig().getBoolean("settings.give-manual-on-join",
                plugin.getConfig().getBoolean("settings.give-manual-on-first-join", true));
        boolean giveInCreative = plugin.getConfig().getBoolean("settings.give-manual-in-creative", true);

        boolean needsStarter = fromJoinOrReload && giveOnJoin
                && !player.getPersistentDataContainer().has(starterKey, PersistentDataType.BYTE);
        boolean needsCreativeManual = player.getGameMode() == GameMode.CREATIVE && giveInCreative;

        if ((needsStarter || needsCreativeManual) && !hasManual(player)) {
            ItemStack manual = plugin.getItemFactory().createItem(SecurityItemType.SECURITYCRAFT_MANUAL, 1);
            PlayerInventory inv = player.getInventory();
            if (inv.getItem(8) == null || inv.getItem(8).getType() == Material.AIR) {
                inv.setItem(8, manual);
            } else {
                inv.addItem(manual);
            }
            player.getPersistentDataContainer().set(starterKey, PersistentDataType.BYTE, (byte) 1);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua><bold>[SecurityCraft]</bold></aqua> <green>Added the <gold>SecurityCraft Manual</gold> to your real inventory! Right-click it (or run <aqua>/sc</aqua>) for all 45 items, or craft them via your Recipe Book (<aqua>E</aqua>).</green>"));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCreativePickBlock(InventoryCreativeEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (player.getGameMode() != GameMode.CREATIVE) return;
        if (event.getSlotType() != InventoryType.SlotType.QUICKBAR) return;

        ItemStack cursor = event.getCursor();
        if (cursor == null || cursor.getType() == Material.AIR || cursor.getAmount() != 1) return;

        // Do not overwrite if the item is already a tagged SecurityCraft item
        if (plugin.getItemFactory().getType(cursor) != null) return;

        // Check if the Creative player is looking directly at a placed SecurityCraft block (middle-click Pick Block)
        Block target = player.getTargetBlockExact(6, FluidCollisionMode.NEVER);
        if (target == null) return;

        SecurityBlockData data = plugin.getBlockDataManager().resolveDoorData(target);
        if (data == null) return;

        if (cursor.getType() == target.getType() || cursor.getType() == data.getType().getMaterial()) {
            event.setCursor(plugin.getItemFactory().createItem(data.getType(), 1));
        }
    }

    private void discoverRecipesSafely(Player player) {
        try {
            if (plugin.getClientCompatManager() != null && !plugin.getClientCompatManager().supportsRecipeBookPackets(player)) {
                return;
            }
            player.discoverRecipes(plugin.getItemFactory().getRegisteredRecipes());
        } catch (Throwable ignored) {
            // Legacy ViaRewind / modded recipe-book filters fall back cleanly to 3x3 Crafting Table & /sc recipe
        }
    }

    private boolean hasManual(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (plugin.getItemFactory().isType(item, SecurityItemType.SECURITYCRAFT_MANUAL)) {
                return true;
            }
        }
        return false;
    }
}

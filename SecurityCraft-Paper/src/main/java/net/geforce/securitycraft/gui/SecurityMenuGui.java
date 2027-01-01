package net.geforce.securitycraft.gui;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.BlockDataManager;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.items.SecurityItemFactory;
import net.geforce.securitycraft.items.SecurityItemType;
import net.geforce.securitycraft.util.VersionCompat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Interactive Java Chest GUIs (and unified entry/PIN/recipe logic) for SecurityCraft.
 * Routes Bedrock players automatically to GeyserFormHook, and Java players to Chest GUIs!
 */
public class SecurityMenuGui {

    private final SecurityCraftPaper plugin;
    private final NamespacedKey actionKey;
    private final Map<UUID, PinSession> pinSessions = new HashMap<>();

    public enum PinMode {
        VERIFY,
        SETUP
    }

    public static class PinSession {
        public final Block targetBlock;
        public final PinMode mode;
        public final StringBuilder buffer = new StringBuilder();
        public boolean toggleMode = false;

        public PinSession(Block targetBlock, PinMode mode) {
            this.targetBlock = targetBlock;
            this.mode = mode;
        }
    }

    public static class ScGuiHolder implements InventoryHolder {
        public final String guiType;
        public final SecurityItemType.Category category;
        public final Block contextBlock;

        public ScGuiHolder(String guiType, SecurityItemType.Category category, Block contextBlock) {
            this.guiType = guiType;
            this.category = category;
            this.contextBlock = contextBlock;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public SecurityMenuGui(SecurityCraftPaper plugin) {
        this.plugin = plugin;
        this.actionKey = new NamespacedKey(plugin, "sc_gui_action");
    }

    // === UNIFIED OPEN METHODS (BEDROCK OR JAVA) ===

    public void openCatalog(Player player, SecurityItemType.Category category) {
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openCatalogForm(player);
            return;
        }
        openJavaCatalog(player, category == null ? SecurityItemType.Category.ACCESS_CONTROL : category);
    }

    public void openRecipeViewer(Player player, SecurityItemType type) {
        if (type == null) return;
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openRecipeForm(player, type);
            return;
        }
        openJavaRecipeGui(player, type);
    }

    public void openKeypadOrSetup(Player player, Block block) {
        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(block);
        if (data == null) return;

        // First-time PIN setup if passcode is null and player is owner
        if (data.getPasscode() == null && player.getUniqueId().equals(data.getOwnerUuid())) {
            openPinSetup(player, block);
            return;
        }

        if (plugin.getBlockDataManager().isLockedOut(block)) {
            long rem = plugin.getBlockDataManager().getLockoutRemainingSeconds(block);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>⚠ Locked down for <gold>" + rem + "s</gold> due to failed passcode attempts!</red>"));
            player.playSound(block.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.4f);
            return;
        }

        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openKeypadForm(player, block);
            return;
        }
        openJavaPinGui(player, block, PinMode.VERIFY);
    }

    public void openPinSetup(Player player, Block block) {
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openPinSetupForm(player, block);
            return;
        }
        openJavaPinGui(player, block, PinMode.SETUP);
    }

    public void openKeycardConfig(Player player, Block block) {
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openKeycardConfigForm(player, block);
            return;
        }
        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(block);
        int req = data != null ? data.getRequiredLevel() : 1;

        Inventory inv = Bukkit.createInventory(new ScGuiHolder("KEYCARD_CONFIG", null, block), 27,
                Component.text("Keycard Reader Level [Current: Lv " + req + "]", NamedTextColor.DARK_BLUE));

        ItemStack bg = makeGuiButton(Material.BLACK_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, "noop");
        for (int s = 0; s < 27; s++) inv.setItem(s, bg);

        for (int lvl = 1; lvl <= 5; lvl++) {
            Material mat = lvl == req ? Material.EMERALD_BLOCK : Material.PAPER;
            ItemStack btn = makeGuiButton(mat, "Set Required Level " + lvl,
                    lvl == req ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                    "lvl:" + lvl, "Click to require Keycard Level " + lvl + "+");
            btn.setAmount(lvl);
            inv.setItem(10 + lvl, btn);
        }

        inv.setItem(20, makeGuiButton(Material.TRIPWIRE_HOOK, "🔑 Revoke Old Keycards (Re-Key)",
                NamedTextColor.GOLD, "reader_rekey",
                "Invalidates all previously swiped keycards for this reader!",
                "Owner must swipe keycards again to authenticate them."));
        inv.setItem(24, makeGuiButton(Material.REDSTONE_BLOCK, "🔒 Lock & Clear Whitelist",
                NamedTextColor.RED, "reader_lock_all",
                "Locks controlled doors & clears all unlocked players.",
                "Players must swipe an authenticated Keycard again."));
        player.openInventory(inv);
    }

    public void openUsernameLogger(Player player, Block block) {
        openUsernameLoggerPage(player, block, false, 0);
    }

    public void openUsernameLoggerPage(Player player, Block block, boolean archiveView, int requestedPage) {
        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(block);
        if (data != null) {
            plugin.getBlockDataManager().archiveOldLoggerEntries(data);
        }

        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openUsernameLoggerForm(player, block, archiveView, requestedPage);
            return;
        }

        List<String> activeLogs = data != null ? data.getAccessLogs() : Collections.emptyList();
        List<String> archivedLogs = data != null ? data.getArchivedLogs() : Collections.emptyList();
        List<String> source = archiveView ? archivedLogs : activeLogs;

        int perPage = 27;
        int totalPages = Math.max(1, (int) Math.ceil(source.size() / (double) perPage));
        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));

        String titlePrefix = archiveView ? "Archived Logs" : "Username Logger";
        Inventory inv = Bukkit.createInventory(
                new ScGuiHolder("LOGGER", null, block),
                36,
                Component.text(titlePrefix + " • Page " + (page + 1) + "/" + totalPages + " (" + source.size() + ")",
                        archiveView ? NamedTextColor.GOLD : NamedTextColor.DARK_AQUA)
        );

        int start = page * perPage;
        int end = Math.min(source.size(), start + perPage);
        int slot = 0;
        if (source.isEmpty()) {
            inv.setItem(13, makeGuiButton(
                    Material.PAPER,
                    archiveView ? "No Archived Logs Yet" : "No Visitors Logged Yet",
                    NamedTextColor.GRAY,
                    "noop",
                    archiveView
                            ? "Logs auto-archive after " + plugin.getConfig().getInt("username-logger.archive-after-hours", 24)
                                    + "h or " + plugin.getConfig().getInt("username-logger.max-active-entries", 54) + " entries."
                            : "Anyone within 5 blocks is permanently logged across pages.",
                    "Logs are never deleted or cleared!"
            ));
        } else {
            for (int i = start; i < end; i++) {
                String entry = source.get(i);
                inv.setItem(slot++, makeGuiButton(
                        Material.PLAYER_HEAD,
                        entry,
                        archiveView ? NamedTextColor.GOLD : NamedTextColor.YELLOW,
                        "noop",
                        (archiveView ? "Archived Entry #" : "Log Entry #") + (i + 1),
                        "Permanent SecurityCraft Log"
                ));
            }
        }

        ItemStack bg = makeGuiButton(Material.BLACK_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, "noop");
        for (int s = 27; s < 36; s++) inv.setItem(s, bg);

        if (page > 0) {
            inv.setItem(27, makeGuiButton(
                    Material.ARROW,
                    "« Previous Page (" + page + "/" + totalPages + ")",
                    NamedTextColor.AQUA,
                    "logger_page:" + archiveView + ":" + (page - 1),
                    "Go back to page " + page
            ));
        }

        inv.setItem(29, makeGuiButton(
                Material.KNOWLEDGE_BOOK,
                "Log Summary (Never Cleared)",
                NamedTextColor.GREEN,
                "noop",
                "Page: " + (page + 1) + " of " + totalPages,
                "Active Logs: " + activeLogs.size(),
                "Archived Logs: " + archivedLogs.size(),
                "Auto-archives after " + plugin.getConfig().getInt("username-logger.archive-after-hours", 24) + "h"
        ));

        if (archiveView) {
            inv.setItem(31, makeGuiButton(
                    Material.WRITABLE_BOOK,
                    "📋 View Active Logs (" + activeLogs.size() + ")",
                    NamedTextColor.AQUA,
                    "logger_page:false:0",
                    "Switch to recent active log pages"
            ));
        } else {
            inv.setItem(31, makeGuiButton(
                    Material.BOOKSHELF,
                    "📦 View Archived Logs (" + archivedLogs.size() + ")",
                    NamedTextColor.GOLD,
                    "logger_page:true:0",
                    "View older auto-archived logs across pages"
            ));
        }

        if (page < totalPages - 1) {
            inv.setItem(35, makeGuiButton(
                    Material.ARROW,
                    "Next Page (" + (page + 2) + "/" + totalPages + ") »",
                    NamedTextColor.AQUA,
                    "logger_page:" + archiveView + ":" + (page + 1),
                    "View page " + (page + 2)
            ));
        }

        player.openInventory(inv);
    }

    public void openCameraMonitor(Player player) {
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openCameraMonitorForm(player);
            return;
        }
        List<Block> cams = plugin.getBlockDataManager().getAccessibleCameras(player);
        Inventory inv = Bukkit.createInventory(new ScGuiHolder("CAMERA_MONITOR", null, null), 36,
                Component.text("SecurityCraft • CCTV Control Room (" + cams.size() + ")", NamedTextColor.DARK_AQUA));

        ItemStack bg = makeGuiButton(Material.BLACK_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, "noop");
        for (int s = 27; s < 36; s++) inv.setItem(s, bg);

        if (cams.isEmpty()) {
            inv.setItem(13, makeGuiButton(Material.BARRIER, "No CCTV Cameras Found", NamedTextColor.RED, "noop",
                    "Place a Security Camera or right-click one with a Camera Monitor!",
                    "Tip: Use /sc camname <name> while looking at a camera to label it."));
        } else {
            for (int i = 0; i < cams.size() && i < 27; i++) {
                Block cam = cams.get(i);
                String name = plugin.getBlockDataManager().getCameraDisplayName(cam, i);
                String key = BlockDataManager.toKey(cam.getLocation());
                inv.setItem(i, makeGuiButton(Material.ENDER_EYE, "📹 " + name,
                        NamedTextColor.AQUA, "cctv:" + key,
                        "World: " + cam.getWorld().getName() + " (" + cam.getX() + ", " + cam.getY() + ", " + cam.getZ() + ")",
                        "▶ Click to enter Live CCTV Feed",
                        "▶ Left/Right-Click in feed to switch cameras"));
            }
            Block firstCam = cams.get(0);
            inv.setItem(31, makeGuiButton(Material.EMERALD_BLOCK, "▶ Quick Enter Camera #1", NamedTextColor.GREEN,
                    "cctv:" + BlockDataManager.toKey(firstCam.getLocation()),
                    "Starts live CCTV monitoring with Night Vision"));
        }

        inv.setItem(27, makeGuiButton(Material.OAK_SIGN, "CCTV Controls", NamedTextColor.GOLD, "noop",
                "• Left/Right-Click in feed: Next / Prev Camera",
                "• Sneak (Shift): Exit CCTV & return safely",
                "• /sc camname <label>: Name looked-at camera",
                "• /sc camnv: Toggle CCTV Night Vision"));
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_OPEN, 0.5f, 1.4f);
    }

    public void openMineRemote(Player player) {
        if (plugin.getBedrockBridge() != null && plugin.getBedrockBridge().isBedrockPlayer(player)) {
            plugin.getBedrockBridge().openMineRemoteForm(player);
            return;
        }
        List<String> mines = plugin.getBlockDataManager().getBoundMines(player);
        Inventory inv = Bukkit.createInventory(new ScGuiHolder("MRAT", null, null), 27,
                Component.text("Mine Remote Access Tool", NamedTextColor.GOLD));

        if (mines.isEmpty()) {
            inv.setItem(13, makeGuiButton(Material.BARRIER, "No Mines Bound", NamedTextColor.RED, "noop",
                    "Shift+Right-Click any mine with this tool to bind it!"));
        } else {
            for (int i = 0; i < mines.size() && i < 6; i++) {
                inv.setItem(10 + i, makeGuiButton(Material.TNT, "Detonate Mine #" + (i + 1),
                        NamedTextColor.RED, "detonate:" + i, "Coords: " + mines.get(i)));
            }
        }
        player.openInventory(inv);
    }

    // === JAVA CHEST CATALOG GUI ===

    private void openJavaCatalog(Player player, SecurityItemType.Category activeCat) {
        Inventory inv = Bukkit.createInventory(new ScGuiHolder("CATALOG", activeCat, null), 54,
                Component.text("SecurityCraft • " + activeCat.getDisplayName(), NamedTextColor.DARK_AQUA));

        // Top row background
        ItemStack bgTop = makeGuiButton(Material.GRAY_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, "noop");
        inv.setItem(1, bgTop);
        inv.setItem(7, bgTop);

        // Top row: Category tabs (slots 2..6)
        SecurityItemType.Category[] cats = SecurityItemType.Category.values();
        Material[] tabIcons = {
                Material.POLISHED_BLACKSTONE_BUTTON,
                Material.REDSTONE_LAMP,
                Material.TNT,
                Material.OBSIDIAN,
                Material.SHEARS
        };
        for (int i = 0; i < cats.length; i++) {
            boolean selected = cats[i] == activeCat;
            inv.setItem(i + 2, makeGuiButton(
                    tabIcons[i],
                    (selected ? "▶ " : "") + cats[i].getDisplayName(),
                    selected ? NamedTextColor.GREEN : NamedTextColor.AQUA,
                    "cat:" + cats[i].name(),
                    selected ? "Currently viewing" : "Click to switch category"
            ));
        }

        // Divider row (slots 9..17)
        ItemStack glass = makeGuiButton(Material.BLACK_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, "noop");
        for (int s = 9; s < 18; s++) inv.setItem(s, glass);

        boolean canGive = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;

        if (canGive) {
            inv.setItem(0, makeGuiButton(
                    Material.CHEST,
                    "Add Category to Real Inv",
                    NamedTextColor.GOLD,
                    "give_category:" + activeCat.name(),
                    "Click to add every item in " + activeCat.getDisplayName() + " to your real inventory!"
            ));
            inv.setItem(8, makeGuiButton(
                    Material.NETHER_STAR,
                    "Creative Starter Kit (9)",
                    NamedTextColor.LIGHT_PURPLE,
                    "give_kit",
                    "Fills your real inventory with 9 essential SecurityCraft blocks & tools!"
            ));
        } else {
            inv.setItem(0, makeGuiButton(
                    Material.KNOWLEDGE_BOOK,
                    "Unlock All 45 Recipes",
                    NamedTextColor.GREEN,
                    "unlock_recipes",
                    "All 45 recipes are in your Recipe Book (E). Click to refresh!"
            ));
            inv.setItem(8, makeGuiButton(
                    Material.CRAFTING_TABLE,
                    "How to Craft",
                    NamedTextColor.YELLOW,
                    "recipe:manual",
                    "Click any item below to view its 3x3 crafting recipe and craft it!"
            ));
        }

        int slot = 18;
        for (SecurityItemType type : SecurityItemType.values()) {
            if (type.getCategory() != activeCat) continue;
            if (slot >= 54) break;
            ItemStack item = plugin.getItemFactory().createItem(type, 1);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(Component.empty());
                if (canGive) {
                    lore.add(Component.text("▶ Left-Click: Grab 1x into Real Inventory", NamedTextColor.GREEN)
                            .decoration(TextDecoration.ITALIC, false));
                    lore.add(Component.text("▶ Shift+Click: Grab Full Stack (64x)", NamedTextColor.AQUA)
                            .decoration(TextDecoration.ITALIC, false));
                    lore.add(Component.text("▶ Right-Click: View Crafting Recipe", NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false));
                } else {
                    lore.add(Component.text("▶ Click: View Crafting Recipe & Craft!", NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(lore);
                meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "give:" + type.getId());
                item.setItemMeta(meta);
            }
            inv.setItem(slot++, item);
        }

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.6f, 1.3f);
    }

    // === JAVA 3x3 CRAFTING RECIPE VIEWER & CRAFTER ===

    private void openJavaRecipeGui(Player player, SecurityItemType type) {
        SecurityItemFactory.RecipeDefinition def = plugin.getItemFactory().getRecipeDefinition(type);
        if (def == null) return;

        Inventory inv = Bukkit.createInventory(new ScGuiHolder("RECIPE", type.getCategory(), null), 45,
                Component.text("Recipe • " + type.getDisplayName(), NamedTextColor.DARK_BLUE));

        ItemStack border = makeGuiButton(Material.BLACK_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, "noop");
        for (int s = 0; s < 45; s++) inv.setItem(s, border);

        // 3x3 Crafting Grid slots: (10,11,12), (19,20,21), (28,29,30)
        int[] gridSlots = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        Material[] mats = def.getGridMaterials();
        for (int i = 0; i < 9; i++) {
            if (mats[i] != null) {
                ItemStack ing = new ItemStack(mats[i], 1);
                ItemMeta m = ing.getItemMeta();
                if (m != null) {
                    m.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "noop");
                    ing.setItemMeta(m);
                }
                inv.setItem(gridSlots[i], ing);
            } else {
                inv.setItem(gridSlots[i], makeGuiButton(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "Empty Slot", NamedTextColor.DARK_GRAY, "noop"));
            }
        }

        // Crafting Table indicator in center-right (slot 23)
        inv.setItem(23, makeGuiButton(
                Material.CRAFTING_TABLE,
                def.shaped ? "Shaped Crafting Recipe" : "Shapeless Crafting Recipe",
                NamedTextColor.GOLD,
                "noop",
                def.shaped ? "Place ingredients in a 3x3 Crafting Table!" : "Works in any Crafting Table or 2x2 Inventory grid!"
        ));

        // Result item in slot 25
        boolean canGive = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;
        ItemStack result = plugin.getItemFactory().createItem(type, def.resultAmount);
        ItemMeta resMeta = result.getItemMeta();
        if (resMeta != null) {
            List<Component> lore = resMeta.lore() != null ? new ArrayList<>(resMeta.lore()) : new ArrayList<>();
            lore.add(Component.empty());
            if (canGive) {
                lore.add(Component.text("▶ Click: Add " + def.resultAmount + "x to Real Inventory", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false));
                lore.add(Component.text("▶ Shift+Click: Add Full Stack (64x)", NamedTextColor.AQUA)
                        .decoration(TextDecoration.ITALIC, false));
            } else {
                lore.add(Component.text("▶ Click to CRAFT using items in your inventory!", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false));
                for (var e : def.getRequiredCounts().entrySet()) {
                    lore.add(Component.text("  • " + e.getValue() + "x " + formatMaterialName(e.getKey()), NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
            resMeta.lore(lore);
            resMeta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, "craft:" + type.getId());
            result.setItemMeta(resMeta);
        }
        inv.setItem(25, result);

        // Back button at slot 36
        inv.setItem(36, makeGuiButton(
                Material.ARROW,
                "« Back to " + type.getCategory().getDisplayName(),
                NamedTextColor.AQUA,
                "cat:" + type.getCategory().name(),
                "Return to the SecurityCraft catalog"
        ));

        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
    }

    // === JAVA CHEST PIN KEYPAD GUI (SOLID NUMERIC KEYS 0-9) ===

    private void openJavaPinGui(Player player, Block block, PinMode mode) {
        PinSession session = new PinSession(block, mode);
        pinSessions.put(player.getUniqueId(), session);
        renderJavaPinGui(player, session);
    }

    private void renderJavaPinGui(Player player, PinSession session) {
        String titleStr = session.mode == PinMode.SETUP
                ? "Set New Passcode (4-8 Digits)"
                : "SecurityCraft Keypad";
        Inventory inv = Bukkit.createInventory(new ScGuiHolder("KEYPAD", null, session.targetBlock), 45,
                Component.text(titleStr, NamedTextColor.DARK_AQUA));

        // Solid dark background so there are NO invisible gaps
        ItemStack bg = makeGuiButton(Material.BLACK_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, "noop");
        for (int s = 0; s < 45; s++) inv.setItem(s, bg);

        // Top display bar (slot 4)
        String displayValue = session.buffer.isEmpty()
                ? "(Tap Numbers Below)"
                : (session.mode == PinMode.SETUP ? session.buffer.toString() : "•".repeat(session.buffer.length()) + " (" + session.buffer.length() + ")");
        inv.setItem(4, makeGuiButton(Material.OAK_SIGN, "PIN: " + displayValue, NamedTextColor.GOLD, "noop",
                session.mode == PinMode.SETUP ? "Tap digits 0-9, then SAVE PASSCODE" : "Default PIN if unset: 1337"));

        // Digits 1-9 in crisp 3x3 grid using solid White Concrete keys with stack amount = digit (1..9)
        int[] digitSlots = {12, 13, 14, 21, 22, 23, 30, 31, 32};
        for (int i = 0; i < 9; i++) {
            int digit = i + 1;
            ItemStack keyBtn = makeGuiButton(
                    Material.WHITE_CONCRETE,
                    String.valueOf(digit),
                    NamedTextColor.AQUA,
                    "digit:" + digit,
                    "Click to enter number " + digit
            );
            keyBtn.setAmount(digit);
            inv.setItem(digitSlots[i], keyBtn);
        }

        // Bottom row: Clear (39), 0 (40), Submit (41)
        inv.setItem(39, makeGuiButton(Material.RED_CONCRETE, "CLEAR", NamedTextColor.RED, "pin_clear",
                "Erase entered digits"));
        inv.setItem(40, makeGuiButton(Material.LIGHT_BLUE_CONCRETE, "0", NamedTextColor.AQUA, "digit:0",
                "Click to enter number 0"));
        inv.setItem(41, makeGuiButton(Material.LIME_CONCRETE,
                session.mode == PinMode.SETUP ? "SAVE PASSCODE" : "SUBMIT PIN",
                NamedTextColor.GREEN, "pin_submit",
                "Confirm entered passcode"));

        if (session.mode == PinMode.VERIFY) {
            inv.setItem(36, makeGuiButton(
                    Material.REDSTONE_BLOCK,
                    "🔒 LOCK & CLEAR WHITELIST",
                    NamedTextColor.RED, "pin_lock_all",
                    "Locks door shut & clears all unlocked/whitelisted players",
                    "Everyone must re-enter the PIN code to open!"
            ));
            inv.setItem(44, makeGuiButton(
                    session.toggleMode ? Material.LEVER : Material.STONE_BUTTON,
                    "Mode: " + (session.toggleMode ? "TOGGLE ON/OFF" : "PULSE (3s)"),
                    NamedTextColor.YELLOW, "pin_toggle",
                    "Click to switch between timed pulse and toggle"
            ));
        }

        player.openInventory(inv);
    }

    // === INVENTORY CLICK HANDLER ===

    public void handleInventoryClick(Player player, Inventory topInv, ItemStack clickedItem,
                                     boolean shiftClick, boolean rightClick) {
        if (!(topInv.getHolder() instanceof ScGuiHolder holder)) return;
        if (clickedItem == null || !clickedItem.hasItemMeta()) return;

        String action = clickedItem.getItemMeta().getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
        if (action == null || action.equals("noop")) return;

        if (action.startsWith("cat:")) {
            SecurityItemType.Category cat = SecurityItemType.Category.valueOf(action.substring(4));
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
            openJavaCatalog(player, cat);
            return;
        }

        if (action.equals("unlock_recipes")) {
            player.discoverRecipes(plugin.getItemFactory().getRegisteredRecipes());
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Unlocked all <gold>45</gold> SecurityCraft recipes in your real Inventory Recipe Book (<aqua>E</aqua>)!</green>"));
            return;
        }

        if (action.equals("give_kit")) {
            boolean canGive = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;
            if (!canGive) return;
            giveCreativeKit(player);
            return;
        }

        if (action.startsWith("give_category:")) {
            boolean canGive = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;
            if (!canGive) return;
            SecurityItemType.Category cat = SecurityItemType.Category.valueOf(action.substring(14));
            int count = 0;
            for (SecurityItemType type : SecurityItemType.values()) {
                if (type.getCategory() == cat) {
                    player.getInventory().addItem(plugin.getItemFactory().createItem(type, 1));
                    count++;
                }
            }
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.9f, 1.2f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Added all <gold>" + count + "</gold> <aqua>" + cat.getDisplayName() + "</aqua> items to your real inventory!</green>"));
            return;
        }

        if (action.startsWith("recipe:")) {
            SecurityItemType type = SecurityItemType.fromId(action.substring(7));
            if (type != null) {
                openJavaRecipeGui(player, type);
            }
            return;
        }

        if (action.startsWith("give:")) {
            SecurityItemType type = SecurityItemType.fromId(action.substring(5));
            if (type == null) return;
            boolean canGive = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;
            if (!canGive || rightClick) {
                openJavaRecipeGui(player, type);
                return;
            }
            int amount = shiftClick ? Math.min(64, type.getMaterial().getMaxStackSize()) : 1;
            player.getInventory().addItem(plugin.getItemFactory().createItem(type, amount));
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.3f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Added <gold>" + amount + "x</gold> <aqua>" + type.getDisplayName() + "</aqua> to your real inventory.</green>"));
            return;
        }

        if (action.startsWith("craft:")) {
            SecurityItemType type = SecurityItemType.fromId(action.substring(6));
            if (type == null) return;
            SecurityItemFactory.RecipeDefinition def = plugin.getItemFactory().getRecipeDefinition(type);
            if (def == null) return;

            boolean canGive = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;
            if (canGive) {
                int amount = shiftClick ? Math.min(64, type.getMaterial().getMaxStackSize()) : def.resultAmount;
                player.getInventory().addItem(plugin.getItemFactory().createItem(type, amount));
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.3f);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ Added <gold>" + amount + "x</gold> <aqua>" + type.getDisplayName() + "</aqua> to your real inventory.</green>"));
            } else {
                craftFromInventory(player, type, def);
            }
            return;
        }

        if (holder.guiType.equals("KEYPAD")) {
            PinSession session = pinSessions.get(player.getUniqueId());
            if (session == null) return;

            if (action.startsWith("digit:")) {
                if (session.buffer.length() < 8) {
                    session.buffer.append(action.substring(6));
                    player.playSound(player.getLocation(), Sound.BLOCK_STONE_BUTTON_CLICK_ON, 0.8f, 1.4f);
                    renderJavaPinGui(player, session);
                }
            } else if (action.equals("pin_clear")) {
                session.buffer.setLength(0);
                player.playSound(player.getLocation(), Sound.BLOCK_STONE_BUTTON_CLICK_OFF, 0.8f, 0.9f);
                renderJavaPinGui(player, session);
            } else if (action.equals("pin_toggle")) {
                session.toggleMode = !session.toggleMode;
                player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, 0.8f, 1.2f);
                renderJavaPinGui(player, session);
            } else if (action.equals("pin_lock_all")) {
                Block target = session.targetBlock;
                SecurityBlockData data = plugin.getBlockDataManager().getBlockData(target);
                if (data != null && !data.isAuthorized(player.getUniqueId())
                        && !data.isCodeAuthorized(player.getUniqueId())) {
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>✘ Enter the code or be authorized before locking & clearing the whitelist!</red>"));
                    return;
                }
                pinSessions.remove(player.getUniqueId());
                Bukkit.getScheduler().runTask(plugin, () -> {
                    player.closeInventory();
                    plugin.getBlockDataManager().lockDeviceAndClearWhitelist(target);
                    player.playSound(target.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 1.0f, 0.7f);
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<gold>🔒 Door locked & whitelist cleared!</gold> <yellow>Everyone must re-enter the code to unlock.</yellow>"));
                });
            } else if (action.equals("pin_submit")) {
                String entered = session.buffer.toString();
                if (session.mode == PinMode.SETUP) {
                    if (!entered.matches("\\d{4,8}")) {
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<red>✘ Passcode must be 4 to 8 digits!</red>"));
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
                        return;
                    }
                    SecurityBlockData data = plugin.getBlockDataManager().getBlockData(session.targetBlock);
                    if (data != null) {
                        data.setPasscode(entered);
                        data.clearCodeAuthorizations();
                        plugin.getBlockDataManager().saveAll();
                    }
                    for (Block controlled : plugin.getBlockDataManager().findControlledDoors(session.targetBlock)) {
                        plugin.getBlockDataManager().forceCloseDoor(controlled);
                    }
                    pinSessions.remove(player.getUniqueId());
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        player.closeInventory();
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<green>✔ Passcode set to <gold>" + entered + "</gold>! Adjacent doors are now PIN-locked per player.</green>"));
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.8f);
                    });
                } else {
                    Block target = session.targetBlock;
                    boolean tMode = session.toggleMode;
                    pinSessions.remove(player.getUniqueId());
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        player.closeInventory();
                        handlePinSubmission(player, target, entered, tMode);
                    });
                }
            }
            return;
        }

        if (action.startsWith("lvl:") && holder.contextBlock != null) {
            int lvl = Integer.parseInt(action.substring(4));
            SecurityBlockData data = plugin.getBlockDataManager().getBlockData(holder.contextBlock);
            if (data != null) {
                data.setRequiredLevel(lvl);
                plugin.getBlockDataManager().saveAll();
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ Keycard Reader updated to require <gold>Level " + lvl + "+</gold>.</green>"));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.6f);
                player.closeInventory();
            }
            return;
        }

        if (action.equals("reader_rekey") && holder.contextBlock != null) {
            SecurityBlockData data = plugin.getBlockDataManager().getBlockData(holder.contextBlock);
            if (data != null && data.getOwnerUuid().equals(player.getUniqueId())) {
                data.regenerateSignature();
                plugin.getBlockDataManager().lockDeviceAndClearWhitelist(holder.contextBlock);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<gold>🔑 Keycard Reader re-keyed!</gold> <yellow>All old keycards were revoked and doors locked. Swipe a Keycard to re-authenticate it.</yellow>"));
                player.playSound(holder.contextBlock.getLocation(), Sound.BLOCK_ANVIL_USE, 0.7f, 1.4f);
                player.closeInventory();
            }
            return;
        }

        if (action.equals("reader_lock_all") && holder.contextBlock != null) {
            SecurityBlockData data = plugin.getBlockDataManager().getBlockData(holder.contextBlock);
            if (data != null && data.getOwnerUuid().equals(player.getUniqueId())) {
                plugin.getBlockDataManager().lockDeviceAndClearWhitelist(holder.contextBlock);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<gold>🔒 Keycard Reader locked & whitelist cleared!</gold> <yellow>Players must swipe an authenticated Keycard again.</yellow>"));
                player.playSound(holder.contextBlock.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 1.0f, 0.7f);
                player.closeInventory();
            }
            return;
        }

        if (action.startsWith("logger_page:") && holder.contextBlock != null) {
            String[] parts = action.split(":");
            if (parts.length == 3) {
                boolean archive = Boolean.parseBoolean(parts[1]);
                int nextPage = 0;
                try {
                    nextPage = Integer.parseInt(parts[2]);
                } catch (NumberFormatException ignored) {}
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
                openUsernameLoggerPage(player, holder.contextBlock, archive, nextPage);
            }
            return;
        }

        if (action.startsWith("cctv:")) {
            Location loc = BlockDataManager.fromKey(action.substring(5));
            player.closeInventory();
            if (loc != null) {
                plugin.getBlockDataManager().startCameraView(player, loc.getBlock());
            }
            return;
        }

        if (action.startsWith("cam:")) {
            int idx = Integer.parseInt(action.substring(4));
            List<String> cams = plugin.getBlockDataManager().getBoundCameras(player);
            if (idx >= 0 && idx < cams.size()) {
                Location loc = BlockDataManager.fromKey(cams.get(idx));
                player.closeInventory();
                if (loc != null) {
                    plugin.getBlockDataManager().startCameraView(player, loc.getBlock());
                }
            }
            return;
        }

        if (action.startsWith("detonate:")) {
            int idx = Integer.parseInt(action.substring(9));
            List<String> mines = plugin.getBlockDataManager().getBoundMines(player);
            if (idx >= 0 && idx < mines.size()) {
                Location loc = BlockDataManager.fromKey(mines.get(idx));
                player.closeInventory();
                if (loc != null) {
                    Block b = loc.getBlock();
                    b.setType(Material.AIR);
                    plugin.getBlockDataManager().unregisterBlock(b);
                    VersionCompat.spawnExplosionParticle(b.getWorld(), b.getLocation().add(0.5, 0.5, 0.5));
                    b.getWorld().createExplosion(b.getLocation().add(0.5, 0.5, 0.5), 3.5f, false, false);
                    player.sendMessage(MiniMessage.miniMessage().deserialize("<red>💥 Remotely detonated mine!</red>"));
                }
            }
        }
    }

    public void giveCreativeKit(Player player) {
        SecurityItemType[] kit = {
                SecurityItemType.KEYPAD,
                SecurityItemType.KEYCARD_READER,
                SecurityItemType.LASER_BLOCK,
                SecurityItemType.SECURITY_CAMERA,
                SecurityItemType.SENTRY,
                SecurityItemType.LANDMINE,
                SecurityItemType.REINFORCED_DOOR,
                SecurityItemType.KEYCARD_LV5,
                SecurityItemType.UNIVERSAL_BLOCK_REMOVER
        };
        for (SecurityItemType item : kit) {
            player.getInventory().addItem(plugin.getItemFactory().createItem(item, 1));
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.3f);
        player.sendMessage(MiniMessage.miniMessage().deserialize(
                "<green>✔ Added 9 essential SecurityCraft blocks & tools to your real inventory!</green>"));
    }

    public void craftFromInventory(Player player, SecurityItemType type, SecurityItemFactory.RecipeDefinition def) {
        PlayerInventory inv = player.getInventory();
        Map<Material, Integer> required = def.getRequiredCounts();
        StringBuilder missing = new StringBuilder();

        for (var entry : required.entrySet()) {
            Material mat = entry.getKey();
            int needed = entry.getValue();
            int have = countVanillaMaterial(inv, mat);
            if (have < needed) {
                missing.append(needed - have).append("x ").append(formatMaterialName(mat)).append(", ");
            }
        }

        if (!missing.isEmpty()) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.5f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>✘ Missing ingredients to craft <aqua>" + type.getDisplayName() + "</aqua>: <gold>"
                            + missing.substring(0, missing.length() - 2) + "</gold></red>"));
            return;
        }

        for (var entry : required.entrySet()) {
            removeVanillaMaterial(inv, entry.getKey(), entry.getValue());
        }
        inv.addItem(plugin.getItemFactory().createItem(type, def.resultAmount));
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.6f);
        player.sendMessage(MiniMessage.miniMessage().deserialize(
                "<green>✔ Crafted <gold>" + def.resultAmount + "x</gold> <aqua>" + type.getDisplayName() + "</aqua> into your real inventory!</green>"));
    }

    private int countVanillaMaterial(PlayerInventory inv, Material mat) {
        int total = 0;
        for (ItemStack item : inv.getStorageContents()) {
            if (item != null && item.getType() == mat && plugin.getItemFactory().getType(item) == null) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private void removeVanillaMaterial(PlayerInventory inv, Material mat, int amount) {
        int rem = amount;
        for (int i = 0; i < inv.getSize() && rem > 0; i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && item.getType() == mat && plugin.getItemFactory().getType(item) == null) {
                int take = Math.min(rem, item.getAmount());
                item.setAmount(item.getAmount() - take);
                inv.setItem(i, item.getAmount() <= 0 ? null : item);
                rem -= take;
            }
        }
    }

    public static String formatMaterialName(Material mat) {
        String[] parts = mat.name().toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!p.isEmpty()) {
                sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)).append(" ");
            }
        }
        return sb.toString().trim();
    }

    public void handlePinSubmission(Player player, Block block, String enteredPin, boolean toggleMode) {
        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(block);
        if (data == null) return;

        boolean ok = plugin.getBlockDataManager().verifyPin(block, enteredPin);
        if (ok) {
            plugin.getBlockDataManager().resetAttempts(player);
            player.playSound(block.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 2.0f);

            if (data.getType() == SecurityItemType.PASSWORD_CHEST || data.getType() == SecurityItemType.PASSWORD_FURNACE) {
                player.sendMessage(MiniMessage.miniMessage().deserialize("<green>✔ Unlocked! Opening secure container.</green>"));
                BlockState state = block.getState();
                if (state instanceof InventoryHolder ih) {
                    player.openInventory(ih.getInventory());
                }
            } else {
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ Code accepted! Door unlocked for <aqua>" + player.getName() + "</aqua> only (you can click the door directly too).</green> <gray>Still <red>LOCKED</red> for strangers — click <gold>🔒 Lock & Clear Whitelist</gold> to re-lock for everyone.</gray>"));
                data.setToggleMode(toggleMode);
                plugin.getBlockDataManager().triggerRedstonePulse(player, block, toggleMode);
            }
        } else {
            int attempts = plugin.getBlockDataManager().recordFailedAttempt(block, player);
            int max = plugin.getConfig().getInt("settings.max-passcode-attempts", 5);
            player.playSound(block.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>✘ Invalid Passcode! (" + attempts + "/" + max + " attempts)</red>"));
        }
    }

    private ItemStack makeGuiButton(Material mat, String name, NamedTextColor color, String actionId, String... loreLines) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false).decoration(TextDecoration.BOLD, true));
            if (loreLines.length > 0) {
                List<Component> lore = new ArrayList<>();
                for (String l : loreLines) {
                    lore.add(Component.text(l, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(lore);
            }
            meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, actionId);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}

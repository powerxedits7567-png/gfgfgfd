package net.geforce.securitycraft.geyser;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.BlockDataManager;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.items.SecurityItemType;
import net.geforce.securitycraft.util.VersionCompat;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.geyser.api.GeyserApi;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles native Bedrock UI forms for Bedrock players connecting via GeyserMC.
 * All callbacks marshal back to the Paper main thread via BukkitScheduler!
 */
public class GeyserFormHook implements BedrockBridge {

    private final SecurityCraftPaper plugin;

    public GeyserFormHook(SecurityCraftPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean isBedrockPlayer(Player player) {
        try {
            return GeyserApi.api().isBedrockPlayer(player.getUniqueId());
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void openKeypadForm(Player player, Block keypadBlock) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(keypadBlock);
        String title = (data != null && data.getType() == SecurityItemType.PASSWORD_CHEST)
                ? "§1§lPASSWORD CHEST"
                : (data != null && data.getType() == SecurityItemType.PASSWORD_FURNACE)
                ? "§1§lPASSWORD FURNACE"
                : "§1§lSECURITYCRAFT KEYPAD";

        CustomForm form = CustomForm.builder()
                .title(title)
                .input("Enter Security Passcode (4-8 digits):", "1337")
                .toggle("Toggle redstone continuously?", data != null && data.isToggleMode())
                .toggle("🔒 Lock Door & Clear Whitelist (require re-entering code)?", false)
                .validResultHandler(response -> {
                    String enteredPin = response.asInput(0);
                    boolean toggleMode = response.asToggle(1);
                    boolean lockAndClear = response.asToggle(2);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (lockAndClear) {
                            boolean allowed = data != null && (
                                    data.isAuthorized(player.getUniqueId())
                                            || data.isCodeAuthorized(player.getUniqueId())
                                            || plugin.getBlockDataManager().verifyPin(keypadBlock, enteredPin));
                            if (!allowed) {
                                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
                                player.sendMessage(MiniMessage.miniMessage().deserialize(
                                        "<red>✘ Enter the valid PIN or be authorized before locking & clearing the whitelist!</red>"));
                                return;
                            }
                            plugin.getBlockDataManager().lockDeviceAndClearWhitelist(keypadBlock);
                            player.playSound(keypadBlock.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 1.0f, 0.7f);
                            player.sendMessage(MiniMessage.miniMessage().deserialize(
                                    "<gold>🔒 Door locked & whitelist cleared!</gold> <yellow>Everyone must re-enter the code to unlock.</yellow>"));
                        } else {
                            plugin.getMenuGui().handlePinSubmission(player, keypadBlock, enteredPin, toggleMode);
                        }
                    });
                })
                .build();

        conn.sendForm(form);
    }

    @Override
    public void openPinSetupForm(Player player, Block targetBlock) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        CustomForm form = CustomForm.builder()
                .title("§2§lSET SECURITY PASSCODE")
                .input("Choose a new PIN (4-8 digits):", "1337")
                .validResultHandler(response -> {
                    String newPin = response.asInput(0);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (newPin == null || !newPin.matches("\\d{4,8}")) {
                            player.sendMessage(MiniMessage.miniMessage().deserialize(
                                    "<red>✘ Passcode must be 4 to 8 numbers (e.g. 1337).</red>"));
                            return;
                        }
                        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(targetBlock);
                        if (data != null) {
                            data.setPasscode(newPin);
                            data.clearCodeAuthorizations();
                            plugin.getBlockDataManager().saveAll();
                            for (Block controlled : plugin.getBlockDataManager().findControlledDoors(targetBlock)) {
                                plugin.getBlockDataManager().forceCloseDoor(controlled);
                            }
                            player.sendMessage(MiniMessage.miniMessage().deserialize(
                                    "<green>✔ Security passcode set to <gold>" + newPin + "</gold>! Adjacent doors are now PIN-locked per player.</green>"));
                            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.8f);
                        }
                    });
                })
                .build();

        conn.sendForm(form);
    }

    @Override
    public void openCatalogForm(Player player) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§1§lSecurityCraft Catalog")
                .content("Select a category to browse all SecurityCraft blocks & gadgets (Bedrock Crossplay):");

        SecurityItemType.Category[] cats = SecurityItemType.Category.values();
        for (SecurityItemType.Category cat : cats) {
            builder.button("§l" + cat.getDisplayName());
        }

        builder.validResultHandler(response -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < cats.length) {
                Bukkit.getScheduler().runTask(plugin, () -> openCategoryItemsForm(player, cats[idx]));
            }
        });

        conn.sendForm(builder.build());
    }

    private void openCategoryItemsForm(Player player, SecurityItemType.Category category) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        List<SecurityItemType> items = new ArrayList<>();
        for (SecurityItemType type : SecurityItemType.values()) {
            if (type.getCategory() == category) {
                items.add(type);
            }
        }

        boolean canGrab = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§1§l" + category.getDisplayName())
                .content(canGrab
                        ? "Tap any SecurityCraft item below to receive it in your real inventory:"
                        : "Tap any item to view its 3x3 crafting recipe and craft it!");

        for (SecurityItemType type : items) {
            builder.button("§9" + type.getDisplayName());
        }
        if (canGrab) {
            builder.button("§2§l+ Add All Category Items to Inventory");
            builder.button("§6§l+ Give Creative Starter Kit (9)");
        }
        builder.button("§c« Back to Categories");

        int giveAllIdx = canGrab ? items.size() : -1;
        int kitIdx = canGrab ? items.size() + 1 : -1;
        int backIdx = canGrab ? items.size() + 2 : items.size();

        builder.validResultHandler(response -> {
            int idx = response.clickedButtonId();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (idx == backIdx) {
                    openCatalogForm(player);
                    return;
                }
                if (canGrab && idx == giveAllIdx) {
                    for (SecurityItemType t : items) {
                        player.getInventory().addItem(plugin.getItemFactory().createItem(t, 1));
                    }
                    player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.2f);
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<green>✔ Added all <gold>" + items.size() + "</gold> <aqua>" + category.getDisplayName() + "</aqua> items to your real inventory!</green>"));
                    return;
                }
                if (canGrab && idx == kitIdx) {
                    plugin.getMenuGui().giveCreativeKit(player);
                    return;
                }
                if (idx >= 0 && idx < items.size()) {
                    SecurityItemType chosen = items.get(idx);
                    if (canGrab) {
                        player.getInventory().addItem(plugin.getItemFactory().createItem(chosen, 1));
                        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.2f);
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<green>✔ Received 1x <aqua>" + chosen.getDisplayName() + "</aqua>!</green>"));
                    } else {
                        openRecipeForm(player, chosen);
                    }
                }
            });
        });

        conn.sendForm(builder.build());
    }

    @Override
    public void openRecipeForm(Player player, SecurityItemType type) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        var def = plugin.getItemFactory().getRecipeDefinition(type);
        if (def == null) return;

        StringBuilder sb = new StringBuilder();
        sb.append("§b").append(type.getDescription()).append("\n\n");
        sb.append("§6Crafting Output: §f").append(def.resultAmount).append("x ").append(type.getDisplayName()).append("\n");
        sb.append("§6Type: §f").append(def.shaped ? "3x3 Shaped Recipe" : "Shapeless Recipe (works in 2x2 too)").append("\n\n");
        sb.append("§eIngredients Required:\n");
        for (var entry : def.getRequiredCounts().entrySet()) {
            sb.append(" §7• §f").append(entry.getValue()).append("x ")
                    .append(net.geforce.securitycraft.gui.SecurityMenuGui.formatMaterialName(entry.getKey())).append("\n");
        }
        if (def.shaped) {
            sb.append("\n§e3x3 Grid Pattern:\n");
            for (String row : def.shape) {
                sb.append(" §7[");
                for (int i = 0; i < row.length(); i++) {
                    char ch = row.charAt(i);
                    sb.append(ch == ' ' ? "_" : ch);
                    if (i < row.length() - 1) sb.append(" ");
                }
                sb.append("]\n");
            }
            for (var entry : def.ingredientMap.entrySet()) {
                sb.append(" §b").append(entry.getKey()).append(" §7= §f")
                        .append(net.geforce.securitycraft.gui.SecurityMenuGui.formatMaterialName(entry.getValue())).append("\n");
            }
        }

        boolean canGive = player.hasPermission("securitycraft.admin.give") || player.getGameMode() == GameMode.CREATIVE;
        SimpleForm form = SimpleForm.builder()
                .title("§1§lRecipe: " + type.getDisplayName())
                .content(sb.toString())
                .button(canGive ? "§2§l+ Add to Real Inventory" : "§2§lCraft Now (From Inventory)")
                .button("§c« Back to Catalog")
                .validResultHandler(response -> {
                    int id = response.clickedButtonId();
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (id == 0) {
                            if (canGive) {
                                player.getInventory().addItem(plugin.getItemFactory().createItem(type, def.resultAmount));
                                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.2f);
                            } else {
                                plugin.getMenuGui().craftFromInventory(player, type, def);
                            }
                        } else if (id == 1) {
                            openCatalogForm(player);
                        }
                    });
                })
                .build();

        conn.sendForm(form);
    }

    @Override
    public void openKeycardConfigForm(Player player, Block readerBlock) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(readerBlock);
        int current = data != null ? data.getRequiredLevel() : 1;

        CustomForm form = CustomForm.builder()
                .title("§9§lKEYCARD READER SETTINGS")
                .slider("Required Security Clearance Level", 1, 5, 1, current)
                .toggle("🔑 Revoke all old Keycards (Re-Key Reader)?", false)
                .toggle("🔒 Lock Door & Clear Unlocked Access?", false)
                .validResultHandler(response -> {
                    int newLvl = (int) response.asSlider(0);
                    boolean rekey = response.asToggle(1);
                    boolean lockClear = response.asToggle(2);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (data != null) {
                            data.setRequiredLevel(newLvl);
                            if (rekey) {
                                data.regenerateSignature();
                            }
                            if (rekey || lockClear) {
                                plugin.getBlockDataManager().lockDeviceAndClearWhitelist(readerBlock);
                            } else {
                                plugin.getBlockDataManager().saveAll();
                            }
                            player.sendMessage(MiniMessage.miniMessage().deserialize(
                                    "<green>✔ Keycard Reader updated to <gold>Level " + newLvl + "+</gold>"
                                            + (rekey ? " <yellow>(Old keycards revoked)</yellow>" : "")
                                            + (lockClear && !rekey ? " <yellow>(Locked & cleared)</yellow>" : "")
                                            + ".</green>"));
                        }
                    });
                })
                .build();

        conn.sendForm(form);
    }

    @Override
    public void openUsernameLoggerForm(Player player, Block loggerBlock) {
        openUsernameLoggerForm(player, loggerBlock, false, 0);
    }

    @Override
    public void openUsernameLoggerForm(Player player, Block loggerBlock, boolean archiveView, int requestedPage) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(loggerBlock);
        if (data != null) {
            plugin.getBlockDataManager().archiveOldLoggerEntries(data);
        }

        List<String> activeLogs = data != null ? data.getAccessLogs() : java.util.Collections.emptyList();
        List<String> archivedLogs = data != null ? data.getArchivedLogs() : java.util.Collections.emptyList();
        List<String> source = archiveView ? archivedLogs : activeLogs;

        int perPage = 10;
        int totalPages = Math.max(1, (int) Math.ceil(source.size() / (double) perPage));
        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));

        StringBuilder sb = new StringBuilder();
        sb.append(archiveView ? "§6Archived Logs" : "§bActive Logs")
                .append(" §7— Page §f").append(page + 1).append("/").append(totalPages)
                .append(" §7(Active: §f").append(activeLogs.size())
                .append(" §7| Archived: §f").append(archivedLogs.size()).append("§7)\n\n");

        if (source.isEmpty()) {
            sb.append(archiveView
                    ? "No archived logs yet. Older logs move here automatically and are never cleared."
                    : "No visitors recorded yet. Logs are saved across pages and archived automatically.");
        } else {
            int start = page * perPage;
            int end = Math.min(source.size(), start + perPage);
            for (int i = start; i < end; i++) {
                sb.append("§e#").append(i + 1).append(" §f").append(source.get(i)).append("\n");
            }
        }

        SimpleForm.Builder builder = SimpleForm.builder()
                .title((archiveView ? "§6§lARCHIVED LOGS " : "§9§lUSERNAME LOGGER ") + "(" + (page + 1) + "/" + totalPages + ")")
                .content(sb.toString());

        List<Runnable> actions = new ArrayList<>();
        if (page > 0) {
            int prev = page - 1;
            builder.button("§b◀ Previous Page (" + page + "/" + totalPages + ")");
            actions.add(() -> openUsernameLoggerForm(player, loggerBlock, archiveView, prev));
        }
        if (page < totalPages - 1) {
            int next = page + 1;
            builder.button("§b▶ Next Page (" + (page + 2) + "/" + totalPages + ")");
            actions.add(() -> openUsernameLoggerForm(player, loggerBlock, archiveView, next));
        }
        if (archiveView) {
            builder.button("§a📋 Back to Active Logs (" + activeLogs.size() + ")");
            actions.add(() -> openUsernameLoggerForm(player, loggerBlock, false, 0));
        } else {
            builder.button("§6📦 View Archived Logs (" + archivedLogs.size() + ")");
            actions.add(() -> openUsernameLoggerForm(player, loggerBlock, true, 0));
        }
        builder.button("§7Close");

        builder.validResultHandler(response -> {
            int clicked = response.clickedButtonId();
            if (clicked >= 0 && clicked < actions.size()) {
                Bukkit.getScheduler().runTask(plugin, actions.get(clicked));
            }
        });

        conn.sendForm(builder.build());
    }

    @Override
    public void openCameraMonitorForm(Player player) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        List<Block> cams = plugin.getBlockDataManager().getAccessibleCameras(player);
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§9§lCCTV CONTROL ROOM (" + cams.size() + ")")
                .content(cams.isEmpty()
                        ? "No Security Cameras found! Place a Security Camera or right-click one with a Camera Monitor. Use /sc camname <name> to label cameras."
                        : "Select a CCTV Camera below to view its live feed (Left/Right-Click to cycle, Sneak to exit):");

        for (int i = 0; i < cams.size(); i++) {
            Block cam = cams.get(i);
            String label = plugin.getBlockDataManager().getCameraDisplayName(cam, i);
            builder.button("§b" + label + " §7[" + cam.getX() + "," + cam.getY() + "," + cam.getZ() + "]");
        }
        builder.button("§7Close");

        builder.validResultHandler(response -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < cams.size()) {
                Block targetCam = cams.get(idx);
                Bukkit.getScheduler().runTask(plugin, () ->
                        plugin.getBlockDataManager().startCameraView(player, targetCam));
            }
        });

        conn.sendForm(builder.build());
    }

    @Override
    public void openMineRemoteForm(Player player) {
        var conn = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (conn == null) return;

        List<String> mines = plugin.getBlockDataManager().getBoundMines(player);
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§6§lMINE REMOTE ACCESS TOOL")
                .content(mines.isEmpty()
                        ? "No mines bound! Shift+Right-Click any placed mine with this tool to bind it."
                        : "Select a bound mine to remotely DETONATE it:");

        for (int i = 0; i < mines.size(); i++) {
            builder.button("§cDetonate Mine #" + (i + 1) + " §7[" + mines.get(i) + "]");
        }
        builder.button("§7Close");

        builder.validResultHandler(response -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < mines.size()) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Location loc = BlockDataManager.fromKey(mines.get(idx));
                    if (loc != null) {
                        Block b = loc.getBlock();
                        b.setType(Material.AIR);
                        plugin.getBlockDataManager().unregisterBlock(b);
                        VersionCompat.spawnExplosionParticle(b.getWorld(), b.getLocation().add(0.5, 0.5, 0.5));
                        b.getWorld().createExplosion(b.getLocation().add(0.5, 0.5, 0.5), 3.5f, false, false);
                        player.sendMessage(MiniMessage.miniMessage().deserialize("<red>💥 Remotely detonated mine!</red>"));
                    }
                });
            }
        });

        conn.sendForm(builder.build());
    }
}

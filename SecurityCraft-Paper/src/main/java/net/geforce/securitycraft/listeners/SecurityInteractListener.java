package net.geforce.securitycraft.listeners;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.gui.SecurityMenuGui;
import net.geforce.securitycraft.items.SecurityItemType;
import net.geforce.securitycraft.util.VersionCompat;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles right-click interactions on all SecurityCraft blocks, tools, gadgets,
 * strict door/keypad locks, CCTV controls, and Java Chest Inventory GUI clicks.
 */
public class SecurityInteractListener implements Listener {

    private final SecurityCraftPaper plugin;
    private final Map<UUID, Long> cctvSwitchCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Long> doorWarnCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Long> doorAuthChatCooldown = new ConcurrentHashMap<>();

    public SecurityInteractListener(SecurityCraftPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();

        // 0. If player is currently viewing a CCTV camera, Right-Click cycles to the previous camera!
        if (plugin.getBlockDataManager().isInCameraView(player)) {
            if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled(true);
                long now = System.currentTimeMillis();
                if (now - cctvSwitchCooldown.getOrDefault(player.getUniqueId(), 0L) > 250L) {
                    cctvSwitchCooldown.put(player.getUniqueId(), now);
                    plugin.getBlockDataManager().cycleCameraView(player, -1);
                }
            }
            return;
        }

        Action action = event.getAction();
        Block clicked = event.getClickedBlock();

        // 0b. Block physical pressure plates next to ANY Reinforced Door or Keypad-locked door (even if open)!
        if (action == Action.PHYSICAL && clicked != null) {
            if (plugin.getBlockDataManager().isNearAnyProtectedDoor(clicked)) {
                event.setCancelled(true);
                sendDoorWarn(player, "<red>✘ Pressure plates cannot open or toggle Reinforced or Keypad-locked doors! Use the Keypad.</red>");
            }
            return;
        }

        if (event.getHand() != EquipmentSlot.HAND) return;
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) return;

        ItemStack hand = player.getInventory().getItemInMainHand();
        SecurityItemType toolType = plugin.getItemFactory().getType(hand);

        // 1. Handle right-click gadgets (work in air OR on block)
        if (toolType != null && !toolType.isPlaceableBlock()) {
            if (handleGadgetUse(event, player, hand, toolType, clicked)) {
                return;
            }
        }

        if (action != Action.RIGHT_CLICK_BLOCK || clicked == null) return;

        // 2. Check if clicked block is a registered SecurityCraft block
        SecurityBlockData data = plugin.getBlockDataManager().resolveDoorData(clicked);
        if (data == null) {
            // 2a. Enforce per-player Keypad/Reader/Scanner lock on ANY adjacent vanilla Door, Trapdoor, or Fence Gate!
            if (clicked.getBlockData() instanceof Openable) {
                SecurityBlockData controller = plugin.getBlockDataManager().findControllingSecurityDevice(clicked);
                if (controller != null) {
                    if (!plugin.getBlockDataManager().canPlayerUseDoor(player, clicked)) {
                        event.setCancelled(true);
                        plugin.getBlockDataManager().forceCloseDoor(clicked);
                        player.playSound(clicked.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.8f, 1.0f);
                        sendDoorWarn(player, "<red>🔒 Locked! Enter the right code on the " + controller.getType().getDisplayName()
                                + " to unlock this door for you.</red>");
                        return;
                    }
                    // Player entered the code / is whitelisted: if Iron Door or Trapdoor, toggle it directly!
                    if (clicked.getType() == Material.IRON_DOOR || clicked.getType() == Material.IRON_TRAPDOOR) {
                        event.setCancelled(true);
                        plugin.getBlockDataManager().toggleDoorManually(player, clicked);
                    } else {
                        plugin.getBlockDataManager().grantTemporaryDoorWindow(clicked, 300L);
                    }
                    sendAuthorizedDoorFeedback(player, clicked);
                    return;
                }
            }

            // 2b. Block vanilla Buttons & Levers placed next to ANY Reinforced Door or Keypad-locked door (even if open)!
            if (isVanillaRedstoneButtonOrLever(clicked.getType())
                    && plugin.getBlockDataManager().isNearAnyProtectedDoor(clicked)) {
                event.setCancelled(true);
                player.playSound(clicked.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
                sendDoorWarn(player, "<red>✘ Vanilla buttons & levers cannot open or toggle Reinforced or Keypad-locked doors! Use the Keypad.</red>");
            }
            return;
        }

        SecurityItemType blockType = data.getType();

        // Trap mines disguised as Chest / Furnace!
        if (blockType == SecurityItemType.CHEST_MINE || blockType == SecurityItemType.FURNACE_MINE) {
            if (!data.isAuthorized(player.getUniqueId())) {
                event.setCancelled(true);
                clicked.setType(Material.AIR);
                plugin.getBlockDataManager().unregisterBlock(clicked);
                VersionCompat.spawnExplosionParticle(clicked.getWorld(), clicked.getLocation().add(0.5, 0.5, 0.5));
                clicked.getWorld().createExplosion(clicked.getLocation().add(0.5, 0.5, 0.5), 4.0f, false, false);
                player.sendMessage(MiniMessage.miniMessage().deserialize("<red>💥 IT'S A TRAP! You triggered a " + blockType.getDisplayName() + "!</red>"));
                return;
            }
        }

        // Password-protected blocks (Keypad, Password Chest, Password Furnace)
        if (blockType.isPasswordProtected()) {
            event.setCancelled(true);
            plugin.getMenuGui().openKeypadOrSetup(player, clicked);
            return;
        }

        // Keycard Reader
        if (blockType == SecurityItemType.KEYCARD_READER) {
            event.setCancelled(true);
            if (player.isSneaking() && data.getOwnerUuid().equals(player.getUniqueId())) {
                plugin.getMenuGui().openKeycardConfig(player, clicked);
            } else {
                plugin.getBlockDataManager().processKeycardSwipe(player, clicked, data.getRequiredLevel());
            }
            return;
        }

        // Username Logger
        if (blockType == SecurityItemType.USERNAME_LOGGER) {
            event.setCancelled(true);
            if (data.isAuthorized(player.getUniqueId())) {
                plugin.getMenuGui().openUsernameLogger(player, clicked);
            } else {
                player.sendMessage(MiniMessage.miniMessage().deserialize("<red>✘ Only the owner can read this Username Logger.</red>"));
            }
            return;
        }

        // Security Camera
        if (blockType == SecurityItemType.SECURITY_CAMERA) {
            event.setCancelled(true);
            if (data.isAuthorized(player.getUniqueId())) {
                plugin.getBlockDataManager().startCameraView(player, clicked);
            } else {
                player.sendMessage(MiniMessage.miniMessage().deserialize("<red>✘ Access denied! Not your Security Camera.</red>"));
            }
            return;
        }

        // CCTV Control Desk block
        if (blockType == SecurityItemType.CCTV_MONITOR) {
            event.setCancelled(true);
            if (data.isAuthorized(player.getUniqueId())) {
                plugin.getMenuGui().openCameraMonitor(player);
            } else {
                player.sendMessage(MiniMessage.miniMessage().deserialize("<red>✘ Access denied! This CCTV Control Desk belongs to " + data.getOwnerName() + ".</red>"));
            }
            return;
        }

        // Automated Sentry Turret: owner/whitelist can rotate/aim barrel to any of the 6 directions
        if (blockType == SecurityItemType.SENTRY) {
            event.setCancelled(true);
            if (!data.isAuthorized(player.getUniqueId())) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<red>✘ Access denied! This Sentry Turret belongs to <gold>" + data.getOwnerName() + "</gold>.</red>"));
                return;
            }
            if (clicked.getBlockData() instanceof Directional dir) {
                BlockFace current = dir.getFacing();
                BlockFace clickedFace = event.getBlockFace();
                BlockFace[] order = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN};
                BlockFace next;
                if (!player.isSneaking() && clickedFace != current && java.util.Arrays.asList(order).contains(clickedFace)) {
                    next = clickedFace;
                } else {
                    int idx = 0;
                    for (int i = 0; i < order.length; i++) {
                        if (order[i] == current) {
                            idx = (i + 1) % order.length;
                            break;
                        }
                    }
                    next = order[idx];
                }
                dir.setFacing(next);
                clicked.setBlockData(dir, false);
                if (plugin.getBlockDisplayManager() != null) {
                    plugin.getBlockDisplayManager().syncBlockDisplay(clicked, data);
                }
                clicked.getWorld().playSound(clicked.getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.7f, 1.3f);
                player.sendActionBar(MiniMessage.miniMessage().deserialize(
                        "<aqua>🎯 Sentry Turret aimed: <gold>" + next.name() + "</gold> <gray>(Click side or Shift+Click to rotate)</gray></aqua>"));
            }
            return;
        }

        // Reinforced Iron Door / Trapdoor: only players who unlocked it via code/reader/scanner/whitelist (or owner if standalone) can open/close it
        if (blockType == SecurityItemType.REINFORCED_DOOR || blockType == SecurityItemType.REINFORCED_TRAPDOOR) {
            event.setCancelled(true);
            if (plugin.getBlockDataManager().canPlayerUseDoor(player, clicked)) {
                plugin.getBlockDataManager().toggleDoorManually(player, clicked);
                sendAuthorizedDoorFeedback(player, clicked);
            } else {
                plugin.getBlockDataManager().forceCloseDoor(clicked);
                player.playSound(clicked.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.8f, 1.0f);
                boolean hasKeypad = plugin.getBlockDataManager().findControllingKeypad(clicked) != null;
                sendDoorWarn(player, hasKeypad
                        ? "<red>🔒 Locked! Enter the right code on the Keypad to unlock this Reinforced Door for you.</red>"
                        : "<yellow>🔒 Reinforced Door! Protected by <gold>" + data.getOwnerName() + "</gold>.</yellow>");
            }
        }
    }

    private void sendAuthorizedDoorFeedback(Player player, Block doorBlock) {
        String reason = plugin.getBlockDataManager().getDoorAccessReason(player, doorBlock);
        if (reason == null) return;

        player.sendActionBar(MiniMessage.miniMessage().deserialize(
                "<green>🔓 Access Granted (<gold>" + reason + "</gold>) • <red>Still LOCKED for strangers!</red></green>"));

        long now = System.currentTimeMillis();
        if (now - doorAuthChatCooldown.getOrDefault(player.getUniqueId(), 0L) > 10_000L) {
            doorAuthChatCooldown.put(player.getUniqueId(), now);
            boolean hasController = plugin.getBlockDataManager().findControllingSecurityDevice(doorBlock) != null;
            String relockHint = hasController
                    ? " <gray>(Still <red>LOCKED</red> for strangers — click <gold>🔒 Lock & Clear Whitelist</gold> on the Keypad/Reader to require the code again.)</gray>"
                    : " <gray>(Still <red>LOCKED</red> for non-whitelisted players!)</gray>";
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>🔓 Door unlocked for <aqua>" + player.getName() + "</aqua> (<gold>" + reason + "</gold>).</green>" + relockHint));
        }
    }

    private void sendDoorWarn(Player player, String msg) {
        long now = System.currentTimeMillis();
        if (now - doorWarnCooldown.getOrDefault(player.getUniqueId(), 0L) > 1200L) {
            doorWarnCooldown.put(player.getUniqueId(), now);
            player.sendMessage(MiniMessage.miniMessage().deserialize(msg));
        }
    }

    private boolean isVanillaRedstoneButtonOrLever(Material mat) {
        String name = mat.name();
        return name.endsWith("_BUTTON") || mat == Material.LEVER;
    }

    private boolean handleGadgetUse(PlayerInteractEvent event, Player player, ItemStack hand,
                                    SecurityItemType toolType, Block clicked) {
        switch (toolType) {
            case SECURITYCRAFT_MANUAL -> {
                event.setCancelled(true);
                plugin.getMenuGui().openCatalog(player, null);
                return true;
            }
            case UNIVERSAL_BLOCK_REMOVER -> {
                if (clicked == null) {
                    if (!plugin.getBlockDataManager().canUseUniversalRemover(player)) {
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<red>✘ Only Server OPs and Staff (LuckPerms) can use the Universal Block Remover!</red>"));
                    }
                    return false;
                }
                event.setCancelled(true);
                plugin.getBlockDataManager().dismantleWithUniversalRemover(player, clicked);
                return true;
            }
            case UNIVERSAL_BLOCK_REINFORCER -> {
                if (clicked == null || clicked.getType() == Material.BEDROCK) return false;
                event.setCancelled(true);
                if (plugin.getBlockDataManager().isSecurityBlock(clicked)) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize("<yellow>This block is already reinforced!</yellow>"));
                    return true;
                }
                SecurityItemType targetType = (clicked.getType() == Material.IRON_DOOR)
                        ? SecurityItemType.REINFORCED_DOOR
                        : (clicked.getType() == Material.IRON_TRAPDOOR ? SecurityItemType.REINFORCED_TRAPDOOR : SecurityItemType.REINFORCED_STONE);
                plugin.getBlockDataManager().registerBlock(clicked, targetType, player);
                if (targetType == SecurityItemType.REINFORCED_DOOR || targetType == SecurityItemType.REINFORCED_TRAPDOOR) {
                    plugin.getBlockDataManager().forceCloseDoor(clicked);
                }
                player.playSound(clicked.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 0.8f, 1.3f);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<aqua>✔ Block reinforced! Immune to TNT, Creepers, Pistons, and unauthorized mining.</aqua>"));
                return true;
            }
            case UNIVERSAL_KEY_CHANGER -> {
                if (clicked == null) return false;
                Block targetBlock = clicked;
                SecurityBlockData targetData = plugin.getBlockDataManager().getBlockData(clicked);

                // Support clicking ANY PIN-locked Door, Trapdoor, or Fence Gate directly (resolves its Keypad)
                if (targetData == null || !targetData.getType().isPasswordProtected()) {
                    SecurityBlockData keypadCtrl = plugin.getBlockDataManager().findControllingKeypad(clicked);
                    if (keypadCtrl != null) {
                        var loc = net.geforce.securitycraft.data.BlockDataManager.fromKey(keypadCtrl.getLocationKey());
                        if (loc != null) {
                            targetBlock = loc.getBlock();
                            targetData = keypadCtrl;
                        }
                    }
                }

                if (targetData == null || !targetData.getType().isPasswordProtected()) {
                    if (plugin.getBlockDataManager().isReinforcedDoor(clicked)) {
                        event.setCancelled(true);
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<yellow>⚠ This door has no Security Keypad next to it! Place a Keypad beside the door to set a PIN.</yellow>"));
                        return true;
                    }
                    return false;
                }

                event.setCancelled(true);
                boolean isOp = player.isOp();
                if (isOp || targetData.isAuthorized(player.getUniqueId())) {
                    if (isOp && !targetData.getOwnerUuid().equals(player.getUniqueId())) {
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<gold>[OP Admin]</gold> <aqua>Changing PIN for <gold>" + targetData.getOwnerName()
                                        + "</gold>'s " + targetData.getType().getDisplayName() + "...</aqua>"));
                    }
                    plugin.getMenuGui().openPinSetup(player, targetBlock);
                } else {
                    player.playSound(clicked.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.8f, 0.7f);
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>✘ Only the owner or an OP admin can reset this PIN!</red>"));
                }
                return true;
            }
            case CODEBREAKER -> {
                if (clicked == null) return false;
                SecurityBlockData data = plugin.getBlockDataManager().getBlockData(clicked);
                if (data == null || !data.getType().isPasswordProtected()) return false;
                event.setCancelled(true);
                player.playSound(clicked.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 1.0f, 1.8f);
                if (ThreadLocalRandom.current().nextInt(100) < 35) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<green>✔ Codebreaker CRACKED the passcode! Unlocking...</green>"));
                    String expectedPin = data.getPasscode() != null ? data.getPasscode() : "1337";
                    plugin.getMenuGui().handlePinSubmission(player, clicked, expectedPin, false);
                } else {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>✘ Codebreaker hack failed! Try again.</red>"));
                    player.playSound(clicked.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
                }
                return true;
            }
            case WIRE_CUTTERS -> {
                if (clicked == null) return false;
                SecurityBlockData data = plugin.getBlockDataManager().getBlockData(clicked);
                if (data != null && data.getType().isMine()) {
                    event.setCancelled(true);
                    clicked.setType(Material.AIR);
                    plugin.getBlockDataManager().unregisterBlock(clicked);
                    clicked.getWorld().dropItemNaturally(clicked.getLocation().add(0.5, 0.5, 0.5),
                            plugin.getItemFactory().createItem(data.getType(), 1));
                    player.playSound(clicked.getLocation(), Sound.ENTITY_SHEEP_SHEAR, 1.0f, 1.2f);
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<green>✔ Safely defused <gold>" + data.getType().getDisplayName() + "</gold>!</green>"));
                    return true;
                }
                return false;
            }
            case CAMERA_MONITOR -> {
                event.setCancelled(true);
                if (clicked != null) {
                    SecurityBlockData data = plugin.getBlockDataManager().getBlockData(clicked);
                    if (data != null && data.getType() == SecurityItemType.SECURITY_CAMERA && data.isAuthorized(player.getUniqueId())) {
                        plugin.getBlockDataManager().bindCamera(player, clicked);
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.7f);
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<aqua>✔ Linked Security Camera at " + clicked.getX() + ", " + clicked.getY() + ", " + clicked.getZ() + " to your CCTV Monitor!</aqua>"));
                        return true;
                    }
                }
                plugin.getMenuGui().openCameraMonitor(player);
                return true;
            }
            case MINE_REMOTE_ACCESS_TOOL -> {
                event.setCancelled(true);
                if (clicked != null && player.isSneaking()) {
                    SecurityBlockData data = plugin.getBlockDataManager().getBlockData(clicked);
                    if (data != null && data.getType().isMine() && data.isAuthorized(player.getUniqueId())) {
                        plugin.getBlockDataManager().bindMine(player, clicked);
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.5f);
                        player.sendMessage(MiniMessage.miniMessage().deserialize(
                                "<gold>✔ Bound " + data.getType().getDisplayName() + " to Remote Access Tool!</gold>"));
                        return true;
                    }
                }
                plugin.getMenuGui().openMineRemote(player);
                return true;
            }
            case PORTABLE_RADAR -> {
                event.setCancelled(true);
                StringBuilder found = new StringBuilder();
                for (Entity e : player.getNearbyEntities(24, 24, 24)) {
                    if (e instanceof Player other && !other.equals(player)) {
                        int dist = (int) other.getLocation().distance(player.getLocation());
                        found.append(other.getName()).append(" (").append(dist).append("m), ");
                    }
                }
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, 1.9f);
                if (found.isEmpty()) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize("<aqua>[Radar] No other players detected within 24 blocks.</aqua>"));
                } else {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<red>[Radar] Detected nearby: <gold>" + found.substring(0, found.length() - 2) + "</gold></red>"));
                }
                return true;
            }
            case TASER -> {
                event.setCancelled(true);
                player.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.7f, 2.0f);
                RayTraceResult trace = player.getWorld().rayTraceEntities(
                        player.getEyeLocation(), player.getEyeLocation().getDirection(), 6.0,
                        e -> e instanceof LivingEntity && !e.equals(player));
                VersionCompat.spawnRedstoneDust(player.getWorld(),
                        player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(2.0)),
                        Color.fromRGB(0, 230, 255), 1.5f);
                if (trace != null && trace.getHitEntity() instanceof LivingEntity target) {
                    target.damage(2.0, player);
                    target.addPotionEffect(new PotionEffect(VersionCompat.getSlownessEffect(), 80, 3));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 80, 2));
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<aqua>⚡ Tased <gold>" + target.getName() + "</gold>!</aqua>"));
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof SecurityMenuGui.ScGuiHolder)) return;

        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;

        plugin.getMenuGui().handleInventoryClick(
                player, event.getView().getTopInventory(), event.getCurrentItem(),
                event.isShiftClick(), event.isRightClick());
    }
}

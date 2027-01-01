package net.geforce.securitycraft.listeners;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.items.SecurityItemType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.entity.EntityBreakDoorEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Handles placing, protecting, dismantling, explosion-proofing, piston-proofing,
 * and blocking vanilla buttons/pressure plates/levers from opening Reinforced or Keypad-locked doors.
 */
public class BlockLifecycleListener implements Listener {

    private static final BlockFace[] ALL_FACES = {
            BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN
    };

    private final SecurityCraftPaper plugin;
    private final java.util.Map<java.util.UUID, Long> baseWarnCooldown = new java.util.concurrent.ConcurrentHashMap<>();

    public BlockLifecycleListener(SecurityCraftPaper plugin) {
        this.plugin = plugin;
    }

    private void sendBaseProtectedMessage(Player player, SecurityBlockData anchor, String actionVerb) {
        long now = System.currentTimeMillis();
        if (now - baseWarnCooldown.getOrDefault(player.getUniqueId(), 0L) > 1500L) {
            baseWarnCooldown.put(player.getUniqueId(), now);
            int radius = plugin.getBlockDataManager().getBaseProtectionRadius();
            player.playSound(player.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.7f, 1.0f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>🛡 Protected Base Zone! You cannot " + actionVerb + " within <gold>"
                            + radius + " blocks</gold> of <gold>" + anchor.getOwnerName()
                            + "</gold>'s <aqua>" + anchor.getType().getDisplayName() + "</aqua>.</red>"));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlockPlaced();

        if (plugin.getConfig().getBoolean("base-protection.prevent-unauthorized-placing", true)) {
            SecurityBlockData baseBlocker = plugin.getBlockDataManager().getBlockingBaseProtectionAnchor(player, block);
            if (baseBlocker != null) {
                event.setCancelled(true);
                sendBaseProtectedMessage(player, baseBlocker, "place blocks");
                return;
            }
        }

        ItemStack hand = event.getItemInHand();
        SecurityItemType type = plugin.getItemFactory().getType(hand);

        // Even if a vanilla door is placed next to an existing Keypad, lock it shut immediately
        if (type == null) {
            if (block.getBlockData() instanceof Openable && plugin.getBlockDataManager().findControllingSecurityDevice(block) != null) {
                plugin.getBlockDataManager().forceCloseDoor(block);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<aqua>🔒 This door is now locked by the adjacent Keypad! Enter the PIN to open it.</aqua>"));
            }
            return;
        }
        if (!type.isPlaceableBlock()) return;

        SecurityBlockData data = plugin.getBlockDataManager().registerBlock(block, type, player);
        player.playSound(block.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.4f, 1.8f);

        // If placing a Keypad / Keycard Reader / Retinal Scanner, immediately lock any controlled doors (direct or on same doorframe)
        if (type == SecurityItemType.KEYPAD || type == SecurityItemType.KEYCARD_READER || type == SecurityItemType.RETINAL_SCANNER) {
            for (Block controlled : plugin.getBlockDataManager().findControlledDoors(block)) {
                plugin.getBlockDataManager().forceCloseDoor(controlled);
            }
        }

        if (type.isPasswordProtected()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua>✔ Placed <bold>" + type.getDisplayName() + "</bold>! Any adjacent doors are now PIN-locked. Choose your PIN now.</aqua>"));
            plugin.getServer().getScheduler().runTaskLater(plugin, () ->
                    plugin.getMenuGui().openPinSetup(player, block), 2L);
        } else if (type == SecurityItemType.LASER_BLOCK) {
            int links = (int) plugin.getBlockDataManager().getActiveLaserStarts().keySet().stream()
                    .filter(k -> k.startsWith(data.getLocationKey() + "->") || k.endsWith("->" + data.getLocationKey()))
                    .count();
            if (links > 0) {
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<green>✔ Laser Block linked! Active laser tripwire beam online.</green>"));
            } else {
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<aqua>✔ Laser Block placed! Place a second Laser Block aligned up to 25 blocks away to link.</aqua>"));
            }
        } else if (type == SecurityItemType.KEYCARD_READER) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua>✔ Placed <bold>Keycard Reader</bold>! Hold a crafted Keycard and Right-Click to authenticate it (Shift+Right-Click for settings).</aqua>"));
        } else if (type == SecurityItemType.SECURITY_CAMERA) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua>📹 Security Camera online! Auto-linked to your CCTV network (use <gold>CCTV Control Desk</gold>, <gold>Camera Monitor</gold>, or <yellow>/sc cctv</yellow>).</aqua>"));
        } else if (type == SecurityItemType.CCTV_MONITOR) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua>🖥 Placed <bold>CCTV Control Desk</bold>! Right-click it anytime to view all your Security Cameras.</aqua>"));
        } else if (type == SecurityItemType.SENTRY) {
            String facingName = (block.getBlockData() instanceof org.bukkit.block.data.Directional d)
                    ? d.getFacing().name() : "UP";
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua>✔ Placed <bold>Automated Sentry Turret</bold> (Facing: <gold>" + facingName
                            + "</gold>). Right-click it anytime to rotate its aim!</aqua>"));
        } else {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<aqua>✔ Placed <bold>" + type.getDisplayName() + "</bold> (Owner: " + player.getName() + ")</aqua>"));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockRedstone(BlockRedstoneEvent event) {
        if (event.getNewCurrent() <= 0) return;
        Block block = event.getBlock();

        // 1. Block redstone current powering ANY Reinforced Door/Trapdoor or Keypad-locked door (open or closed)
        if (plugin.getBlockDataManager().isProtectedDoorBlock(block)) {
            event.setNewCurrent(0);
            if (!plugin.getBlockDataManager().isDoorTemporarilyUnlocked(block)) {
                Bukkit.getScheduler().runTask(plugin, () -> plugin.getBlockDataManager().forceCloseDoor(block));
            }
            return;
        }

        // 2. Block non-SecurityCraft redstone sources (buttons, pressure plates, levers, wires) near protected doors
        if (!plugin.getBlockDataManager().isSecurityBlock(block)
                && plugin.getBlockDataManager().isNearAnyProtectedDoor(block)) {
            event.setNewCurrent(0);
            for (BlockFace face : ALL_FACES) {
                Block adj = block.getRelative(face);
                if (plugin.getBlockDataManager().isDoorSecurityLocked(adj)) {
                    Bukkit.getScheduler().runTask(plugin, () -> plugin.getBlockDataManager().forceCloseDoor(adj));
                }
            }
        }
    }

    /**
     * Cancels Survival-mode mining/crack progress immediately on protected doors,
     * Keypads, protected buttons, SecurityCraft blocks, and supporting/nearby blocks.
     * If held by OP or Staff, Universal Block Remover removes the target immediately on Left-Click!
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockDamage(BlockDamageEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        ItemStack hand = player.getInventory().getItemInMainHand();
        boolean hasRemover = plugin.getItemFactory().getType(hand) == SecurityItemType.UNIVERSAL_BLOCK_REMOVER;

        boolean hardProtected = plugin.getBlockDataManager().resolveDoorData(block) != null
                || plugin.getBlockDataManager().findControllingSecurityDevice(block) != null
                || plugin.getBlockDataManager().isProtectedButton(block)
                || plugin.getBlockDataManager().isSupportingProtectedBlock(block);

        SecurityBlockData baseBlocker = plugin.getBlockDataManager().getBlockingBaseProtectionAnchor(player, block);
        SecurityBlockData nearbyOwner = plugin.getBlockDataManager().getNearbyProtectedZoneOwner(block);
        boolean nearbyBlocked = nearbyOwner != null
                && (!nearbyOwner.isAuthorized(player.getUniqueId())
                        || (hasRemover && plugin.getBlockDataManager().canUseUniversalRemover(player)));

        if (!hardProtected && baseBlocker == null && !nearbyBlocked) return;

        event.setCancelled(true);
        if (hasRemover) {
            plugin.getBlockDataManager().dismantleWithUniversalRemover(player, block);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        boolean hasRemover = plugin.getItemFactory().getType(hand) == SecurityItemType.UNIVERSAL_BLOCK_REMOVER;

        SecurityBlockData data = plugin.getBlockDataManager().resolveDoorData(block);
        SecurityBlockData controller = (data == null)
                ? plugin.getBlockDataManager().findControllingSecurityDevice(block) : null;
        boolean protectedBtn = (data == null && controller == null)
                && plugin.getBlockDataManager().isProtectedButton(block);
        boolean supporting = (data == null && controller == null && !protectedBtn)
                && plugin.getBlockDataManager().isSupportingProtectedBlock(block);
        SecurityBlockData baseBlocker = (data == null && controller == null && !protectedBtn && !supporting)
                ? plugin.getBlockDataManager().getBlockingBaseProtectionAnchor(player, block) : null;
        SecurityBlockData nearbyOwner = (data == null && controller == null && !protectedBtn && !supporting && baseBlocker == null)
                ? plugin.getBlockDataManager().getNearbyProtectedZoneOwner(block) : null;
        boolean nearbyBlocked = nearbyOwner != null
                && (!nearbyOwner.isAuthorized(player.getUniqueId())
                        || (hasRemover && plugin.getBlockDataManager().canUseUniversalRemover(player)));

        if (data == null && controller == null && !protectedBtn && !supporting && baseBlocker == null && !nearbyBlocked) {
            return;
        }

        event.setCancelled(true);
        if (hasRemover) {
            plugin.getBlockDataManager().dismantleWithUniversalRemover(player, block);
            return;
        }

        if (baseBlocker != null) {
            sendBaseProtectedMessage(player, baseBlocker, "break blocks");
            return;
        }

        player.playSound(block.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.7f, 1.0f);
        if (plugin.getBlockDataManager().canUseUniversalRemover(player)) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<yellow>⚠ Protected by SecurityCraft! Hold the <aqua>Universal Block Remover</aqua> (Right-Click or Left-Click) to remove.</yellow>"));
        } else if (data != null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>✘ Unbreakable SecurityCraft block! Owned by <gold>" + data.getOwnerName() + "</gold> (Only OPs & Staff can remove).</red>"));
        } else if (controller != null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>🔒 Protected door! Owned by <gold>" + controller.getOwnerName() + "</gold> — cannot be broken.</red>"));
        } else if (protectedBtn) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>🔒 Protected button attached to a SecurityCraft door/device — cannot be broken!</red>"));
        } else {
            String ownerName = nearbyOwner != null ? nearbyOwner.getOwnerName() : "an owner";
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>🔒 Protected zone! You cannot break blocks near, under, or next to <gold>" + ownerName + "</gold>'s door or button.</red>"));
        }
    }

    /**
     * Prevents Survival players from pouring Water/Lava buckets onto Keypads, Buttons, Mines, Doors,
     * protected surrounds, or inside another player's protected base perimeter.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Block target = event.getBlock();
        Player player = event.getPlayer();
        SecurityBlockData baseBlocker = plugin.getBlockDataManager().getBlockingBaseProtectionAnchor(player, target);
        if (baseBlocker != null) {
            event.setCancelled(true);
            sendBaseProtectedMessage(player, baseBlocker, "empty buckets");
            return;
        }
        if (plugin.getBlockDataManager().isReinforcedOrProtected(target)
                || plugin.getBlockDataManager().isProtectedButton(target)
                || plugin.getBlockDataManager().isNearSecurityLockedDoor(target)
                || plugin.getBlockDataManager().isNearProtectedDoorOrButton(target)) {
            event.setCancelled(true);
            player.playSound(target.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.7f, 1.0f);
        }
    }

    /**
     * Prevents neighbor block-physics updates from popping Keypads, Protected Buttons, Mines, or Doors off.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPhysics(BlockPhysicsEvent event) {
        Block b = event.getBlock();
        if (b.getBlockData() instanceof org.bukkit.block.data.type.Switch
                || b.getBlockData() instanceof org.bukkit.block.data.type.TripwireHook
                || b.getType().name().contains("PRESSURE_PLATE")
                || b.getType().name().contains("RAIL")) {
            if (plugin.getBlockDataManager().isReinforcedOrProtected(b)
                    || plugin.getBlockDataManager().isProtectedButton(b)) {
                event.setCancelled(true);
            }
        } else if (b.getBlockData() instanceof org.bukkit.block.data.type.Door door) {
            if (plugin.getBlockDataManager().isReinforcedOrProtected(b)) {
                boolean missingSupport = (door.getHalf() == org.bukkit.block.data.Bisected.Half.BOTTOM)
                        ? !b.getRelative(BlockFace.DOWN).getType().isSolid()
                        : b.getRelative(BlockFace.DOWN).getType() != b.getType();
                if (missingSupport) {
                    event.setCancelled(true);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityBreakDoor(EntityBreakDoorEvent event) {
        if (plugin.getBlockDataManager().isReinforcedOrProtected(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    private boolean isHardProtectedBlock(Block b) {
        return plugin.getBlockDataManager().isReinforcedOrProtected(b)
                || plugin.getBlockDataManager().isProtectedButton(b)
                || plugin.getBlockDataManager().isSupportingProtectedBlock(b)
                || plugin.getBlockDataManager().isNearProtectedDoorOrButton(b);
    }

    private boolean isProtectedZoneBlock(Block b) {
        return isHardProtectedBlock(b)
                || plugin.getBlockDataManager().isInsideBaseProtectionZone(b);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (isProtectedZoneBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (isProtectedZoneBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockIgnite(BlockIgniteEvent event) {
        Block block = event.getBlock();
        if (isHardProtectedBlock(block)) {
            event.setCancelled(true);
            return;
        }
        if (plugin.getBlockDataManager().isInsideBaseProtectionZone(block)) {
            if (event.getPlayer() == null
                    || plugin.getBlockDataManager().getBlockingBaseProtectionAnchor(event.getPlayer(), block) != null) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFluidWash(BlockFromToEvent event) {
        Block toBlock = event.getToBlock();
        if (isHardProtectedBlock(toBlock)) {
            event.setCancelled(true);
            return;
        }
        if (plugin.getBlockDataManager().isInsideBaseProtectionZone(toBlock)
                && !plugin.getBlockDataManager().isInsideBaseProtectionZone(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isProtectedZoneBlock);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isProtectedZoneBlock);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        boolean pistonOutside = !plugin.getBlockDataManager().isInsideBaseProtectionZone(event.getBlock());
        for (Block b : event.getBlocks()) {
            if (isHardProtectedBlock(b)
                    || (pistonOutside && (plugin.getBlockDataManager().isInsideBaseProtectionZone(b)
                    || plugin.getBlockDataManager().isInsideBaseProtectionZone(b.getRelative(event.getDirection()))))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        boolean pistonOutside = !plugin.getBlockDataManager().isInsideBaseProtectionZone(event.getBlock());
        for (Block b : event.getBlocks()) {
            if (isHardProtectedBlock(b)
                    || (pistonOutside && plugin.getBlockDataManager().isInsideBaseProtectionZone(b))) {
                event.setCancelled(true);
                return;
            }
        }
    }
}

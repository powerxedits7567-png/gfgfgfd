package net.geforce.securitycraft.data;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.items.SecurityItemType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;
import org.bukkit.block.data.type.Door;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Full persistent manager for SecurityCraft blocks, strict keypad-locked & reinforced doors,
 * laser links, persistent CCTV camera networks, passcodes, whitelists, and PlugMan-safe cleanup.
 */
public class BlockDataManager {

    private static final BlockFace[] ADJACENT_FACES = {
            BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN
    };
    private static final BlockFace[] HORIZONTAL_FACES = {
            BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
    };

    private final SecurityCraftPaper plugin;
    private final File dataFile;
    private final Map<String, SecurityBlockData> blocks = new ConcurrentHashMap<>();
    private final Map<String, Location> activeLaserPairs = new ConcurrentHashMap<>();
    private final Map<String, Location> laserPairEnds = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> failedAttempts = new ConcurrentHashMap<>();
    private final Map<String, Long> keypadLockouts = new ConcurrentHashMap<>();
    private final Map<UUID, Long> removerWarnCooldown = new ConcurrentHashMap<>();

    // Door security unlock windows (normalized door key -> expiry epoch ms, Long.MAX_VALUE when toggled ON)
    private final Map<String, Long> unlockedDoors = new ConcurrentHashMap<>();

    // Active CCTV viewing sessions (restored cleanly on sneak, quit, or PlugMan disable)
    private final Map<UUID, CameraSession> cameraSessions = new ConcurrentHashMap<>();
    // Persistent bound cameras per player for CCTV & Camera Monitor
    private final Map<UUID, List<String>> boundCameras = new ConcurrentHashMap<>();
    // Bound mines per player for MRAT
    private final Map<UUID, List<String>> boundMines = new ConcurrentHashMap<>();

    public static class CameraSession {
        public final Location returnLocation;
        public final GameMode returnGameMode;
        public final float returnFlySpeed;
        public final UUID decoyEntityId;
        public UUID cameraEntityId;
        public String cameraKey;
        public int cameraIndex;
        public boolean nightVision;
        public long switchingUntilMs;

        public CameraSession(Location returnLocation, GameMode returnGameMode, float returnFlySpeed,
                             UUID decoyEntityId, String cameraKey, int cameraIndex, boolean nightVision) {
            this.returnLocation = returnLocation;
            this.returnGameMode = returnGameMode;
            this.returnFlySpeed = returnFlySpeed;
            this.decoyEntityId = decoyEntityId;
            this.cameraKey = cameraKey;
            this.cameraIndex = cameraIndex;
            this.nightVision = nightVision;
        }
    }

    public BlockDataManager(SecurityCraftPaper plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "blocks.yml");
        loadAll();
    }

    public static String toKey(Location loc) {
        if (loc == null || loc.getWorld() == null) return "";
        return loc.getWorld().getName() + "," + loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ();
    }

    public static Location fromKey(String key) {
        if (key == null || key.isEmpty()) return null;
        String[] parts = key.split(",");
        if (parts.length != 4) return null;
        World w = Bukkit.getWorld(parts[0]);
        if (w == null) return null;
        try {
            return new Location(w, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public SecurityBlockData registerBlock(Block block, SecurityItemType type, Player owner) {
        String key = toKey(block.getLocation());
        SecurityBlockData data = new SecurityBlockData(key, type, owner.getUniqueId(), owner.getName());
        if (type.isPasswordProtected()) {
            data.setPasscode(null);
        }
        if (type == SecurityItemType.KEYCARD_READER) {
            data.getOrCreateSignature();
        }
        if (type == SecurityItemType.SECURITY_CAMERA) {
            float yaw = owner.getLocation().getYaw();
            float pitch = 15f;
            if (block.getBlockData() instanceof Directional dir) {
                switch (dir.getFacing()) {
                    case NORTH -> yaw = 180f;
                    case SOUTH -> yaw = 0f;
                    case EAST -> yaw = -90f;
                    case WEST -> yaw = 90f;
                    case UP -> pitch = -65f;
                    case DOWN -> pitch = 75f;
                    default -> {}
                }
            }
            data.setYaw(yaw);
            data.setPitch(pitch);
        }
        blocks.put(key, data);

        if (type == SecurityItemType.LASER_BLOCK) {
            recalculateLaserLinks(block, data);
        }
        if (type == SecurityItemType.SECURITY_CAMERA) {
            bindCamera(owner, block);
        }

        if (plugin.getBlockDisplayManager() != null) {
            plugin.getBlockDisplayManager().syncBlockDisplay(block, data);
        }

        saveAll();
        return data;
    }

    public SecurityBlockData getBlockData(Block block) {
        if (block == null) return null;
        return blocks.get(toKey(block.getLocation()));
    }

    public SecurityBlockData getBlockData(Location loc) {
        if (loc == null) return null;
        return blocks.get(toKey(loc));
    }

    public SecurityBlockData getBlockDataByKey(String key) {
        return blocks.get(key);
    }

    public Collection<SecurityBlockData> getAllBlocks() {
        return blocks.values();
    }

    public void unregisterBlock(Block block) {
        if (block == null) return;
        String key = toKey(block.getLocation());
        SecurityBlockData removed = blocks.remove(key);
        if (removed != null && removed.getType() == SecurityItemType.LASER_BLOCK) {
            removeLaserPairsFor(key);
        }
        if (plugin.getBlockDisplayManager() != null) {
            plugin.getBlockDisplayManager().removeBlockDisplay(block);
        }
        unlockedDoors.remove(normalizeDoorKey(block));
        saveAll();
    }

    public boolean isSecurityBlock(Block block) {
        return getBlockData(block) != null;
    }

    public boolean isReinforcedOrProtected(Block block) {
        if (block == null) return false;
        SecurityBlockData data = resolveDoorData(block);
        if (data != null) return true;
        return findControllingSecurityDevice(block) != null;
    }

    /**
     * Returns true if this block is a Reinforced Door/Trapdoor OR any door/trapdoor/fence gate
     * controlled by a SecurityCraft Keypad, Keycard Reader, or Retinal Scanner (open or closed).
     */
    public boolean isProtectedDoorBlock(Block block) {
        if (block == null || !(block.getBlockData() instanceof Openable)) return false;
        return isReinforcedDoor(block) || findControllingSecurityDevice(block) != null;
    }

    public boolean isNearAnyProtectedDoor(Block block) {
        if (block == null || blocks.isEmpty()) return false;
        for (BlockFace face : ADJACENT_FACES) {
            Block adj = block.getRelative(face);
            if (isProtectedDoorBlock(adj)) {
                return true;
            }
            if (face == BlockFace.DOWN) {
                for (BlockFace h : HORIZONTAL_FACES) {
                    if (isProtectedDoorBlock(adj.getRelative(h))) {
                        return true;
                    }
                }
            } else if (face == BlockFace.UP && isProtectedDoorBlock(adj.getRelative(BlockFace.UP))) {
                return true;
            }
        }
        Block host = getAttachedHostBlock(block);
        if (host != null) {
            for (BlockFace face : ADJACENT_FACES) {
                if (isProtectedDoorBlock(host.getRelative(face))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns true if this block is a SecurityCraft Keypad OR a vanilla Button/Lever attached to
     * or adjacent to a protected Door / SecurityCraft block.
     */
    public boolean isProtectedButton(Block block) {
        if (block == null) return false;
        if (!(block.getBlockData() instanceof org.bukkit.block.data.type.Switch)) return false;
        if (isSecurityBlock(block) || isNearAnyProtectedDoor(block)) return true;
        Block host = getAttachedHostBlock(block);
        if (host != null && (isReinforcedOrProtected(host) || isNearAnyProtectedDoor(host))) {
            return true;
        }
        for (BlockFace face : ADJACENT_FACES) {
            Block adj = block.getRelative(face);
            if (isReinforcedOrProtected(adj)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if breaking/moving/burning this block would pop off a protected Door,
     * Keypad, protected Button, Mine, Claymore, or other SecurityCraft block mounted on top of or against it.
     */
    public boolean isSupportingProtectedBlock(Block block) {
        if (block == null) return false;
        Block above = block.getRelative(BlockFace.UP);
        if (isReinforcedOrProtected(above) || isProtectedButton(above)) {
            return true;
        }
        for (BlockFace face : ADJACENT_FACES) {
            Block adj = block.getRelative(face);
            if (isSecurityBlock(adj) || isProtectedButton(adj)) {
                Block host = getAttachedHostBlock(adj);
                if (host != null && host.getX() == block.getX()
                        && host.getY() == block.getY()
                        && host.getZ() == block.getZ()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns the SecurityBlockData owning a nearby protected Door, Keypad, Keycard Reader,
     * Retinal Scanner, or protected Button if `block` is near, under, or next to it.
     */
    public SecurityBlockData getNearbyProtectedZoneOwner(Block block) {
        if (block == null || blocks.isEmpty()) return null;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    Block probe = block.getRelative(dx, dy, dz);

                    SecurityBlockData sec = resolveDoorData(probe);
                    if (sec != null && (sec.getType() == SecurityItemType.KEYPAD
                            || sec.getType() == SecurityItemType.KEYCARD_READER
                            || sec.getType() == SecurityItemType.RETINAL_SCANNER
                            || sec.getType() == SecurityItemType.REINFORCED_DOOR
                            || sec.getType() == SecurityItemType.REINFORCED_TRAPDOOR)) {
                        return sec;
                    }

                    if (probe.getBlockData() instanceof Openable) {
                        SecurityBlockData controller = findControllingSecurityDevice(probe);
                        if (controller != null) {
                            return controller;
                        }
                    }

                    if (probe.getBlockData() instanceof org.bukkit.block.data.type.Switch && isProtectedButton(probe)) {
                        SecurityBlockData btnData = getBlockData(probe);
                        if (btnData != null) return btnData;
                        for (int ox = -1; ox <= 1; ox++) {
                            for (int oy = -1; oy <= 1; oy++) {
                                for (int oz = -1; oz <= 1; oz++) {
                                    Block p2 = probe.getRelative(ox, oy, oz);
                                    SecurityBlockData d2 = resolveDoorData(p2);
                                    if (d2 != null) return d2;
                                    if (p2.getBlockData() instanceof Openable) {
                                        SecurityBlockData c2 = findControllingSecurityDevice(p2);
                                        if (c2 != null) return c2;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    public boolean isNearProtectedDoorOrButton(Block block) {
        return getNearbyProtectedZoneOwner(block) != null;
    }

    // === CONFIGURABLE BASE PERIMETER PROTECTION RADIUS ===

    public int getBaseProtectionRadius() {
        return Math.max(0, plugin.getConfig().getInt("base-protection.radius", 8));
    }

    /**
     * Returns true if `block` falls within the configured base-protection radius of ANY
     * placed base security anchor (Keypad, Keycard Reader, Retinal Scanner, Reinforced Door/Trapdoor, or CCTV Desk).
     */
    public boolean isInsideBaseProtectionZone(Block block) {
        if (block == null || blocks.isEmpty()) return false;
        int radius = getBaseProtectionRadius();
        if (radius <= 0) return false;
        for (SecurityBlockData anchor : blocks.values()) {
            if (anchor.isBaseProtectionAnchor() && anchor.isWithinRadius(block, radius)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if `player` is blocked from breaking, placing, or grieving `block` because it is inside
     * another player's protected base perimeter (`base-protection.radius`).
     * Returns the blocking anchor SecurityBlockData if unauthorized, or null if allowed.
     */
    public SecurityBlockData getBlockingBaseProtectionAnchor(Player player, Block block) {
        if (block == null || blocks.isEmpty()) return null;
        int radius = getBaseProtectionRadius();
        if (radius <= 0) return null;

        if (player != null && player.isOp() && plugin.getConfig().getBoolean("base-protection.allow-op-bypass", true)) {
            return null;
        }

        boolean allowAuthorized = plugin.getConfig().getBoolean("base-protection.allow-authorized-players", true);
        UUID playerUuid = player != null ? player.getUniqueId() : null;

        List<SecurityBlockData> matching = null;
        for (SecurityBlockData anchor : blocks.values()) {
            if (anchor.isBaseProtectionAnchor() && anchor.isWithinRadius(block, radius)) {
                if (matching == null) matching = new ArrayList<>();
                matching.add(anchor);
            }
        }
        if (matching == null) return null;

        if (allowAuthorized && playerUuid != null) {
            // Check per-owner: a player is authorized for an owner's base if they are the owner
            // OR whitelisted on ANY matching base anchor belonging to that same owner.
            Set<UUID> authorizedOwners = new HashSet<>();
            for (SecurityBlockData anchor : matching) {
                if (anchor.isAuthorized(playerUuid)) {
                    authorizedOwners.add(anchor.getOwnerUuid());
                }
            }
            for (SecurityBlockData anchor : matching) {
                if (!authorizedOwners.contains(anchor.getOwnerUuid())) {
                    return anchor;
                }
            }
            return null;
        }

        return matching.get(0);
    }

    public SecurityBlockData resolveDoorData(Block block) {
        if (block == null) return null;
        SecurityBlockData direct = getBlockData(block);
        if (direct != null) return direct;
        if (block.getBlockData() instanceof Door || block.getType() == Material.IRON_DOOR) {
            SecurityBlockData below = getBlockData(block.getRelative(BlockFace.DOWN));
            if (below != null) return below;
            return getBlockData(block.getRelative(BlockFace.UP));
        }
        return null;
    }

    // === STRICT REINFORCED & KEYPAD-LOCKED DOOR ENFORCEMENT ===

    public Block getDoorBottomHalf(Block doorBlock) {
        if (doorBlock == null) return null;
        if (doorBlock.getBlockData() instanceof Door door && door.getHalf() == Bisected.Half.TOP) {
            Block below = doorBlock.getRelative(BlockFace.DOWN);
            if (below.getType() == doorBlock.getType()) {
                return below;
            }
        }
        return doorBlock;
    }

    public String normalizeDoorKey(Block doorBlock) {
        return toKey(getDoorBottomHalf(doorBlock).getLocation());
    }

    public boolean isReinforcedDoor(Block block) {
        SecurityBlockData data = resolveDoorData(block);
        return data != null && (data.getType() == SecurityItemType.REINFORCED_DOOR
                || data.getType() == SecurityItemType.REINFORCED_TRAPDOOR);
    }

    /**
     * Resolves the supporting block a wall/floor/ceiling-mounted Switch (Keypad/Button)
     * or wall-mounted TripwireHook (Claymore) is attached to.
     */
    public Block getAttachedHostBlock(Block deviceBlock) {
        if (deviceBlock == null) return null;
        if (deviceBlock.getBlockData() instanceof org.bukkit.block.data.type.Switch sw) {
            return switch (sw.getAttachedFace()) {
                case FLOOR -> deviceBlock.getRelative(BlockFace.DOWN);
                case CEILING -> deviceBlock.getRelative(BlockFace.UP);
                case WALL -> deviceBlock.getRelative(sw.getFacing().getOppositeFace());
            };
        }
        if (deviceBlock.getBlockData() instanceof org.bukkit.block.data.type.TripwireHook hook) {
            return deviceBlock.getRelative(hook.getFacing().getOppositeFace());
        }
        return null;
    }

    /**
     * Finds ALL doors/trapdoors/fence gates (normalized to Door bottom half + double-door twins)
     * controlled by this Keypad, Keycard Reader, or Retinal Scanner — including diagonal doorframe
     * placements and doors adjacent to the supporting wall block.
     */
    public Set<Block> findControlledDoors(Block deviceBlock) {
        Set<Block> found = new LinkedHashSet<>();
        if (deviceBlock == null) return found;

        List<Block> anchors = new ArrayList<>();
        anchors.add(deviceBlock);
        Block host = getAttachedHostBlock(deviceBlock);
        if (host != null) {
            anchors.add(host);
        }

        for (Block anchor : anchors) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Block candidate = anchor.getRelative(dx, dy, dz);
                        if (candidate.getBlockData() instanceof Openable) {
                            Block bottom = getDoorBottomHalf(candidate);
                            found.add(bottom);
                            if (bottom.getBlockData() instanceof Door) {
                                for (BlockFace h : HORIZONTAL_FACES) {
                                    Block twin = bottom.getRelative(h);
                                    if (twin.getType() == bottom.getType() && twin.getBlockData() instanceof Door) {
                                        found.add(getDoorBottomHalf(twin));
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return found;
    }

    /**
     * Finds ALL Keypads, Keycard Readers, and Retinal Scanners controlling this door,
     * guaranteed symmetric with findControlledDoors().
     */
    public List<SecurityBlockData> findControllingDevices(Block block) {
        List<SecurityBlockData> controllers = new ArrayList<>();
        if (block == null || !(block.getBlockData() instanceof Openable)) return controllers;

        Block bottom = getDoorBottomHalf(block);
        Set<String> seenKeys = new HashSet<>();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    Block probe = bottom.getRelative(dx, dy, dz);
                    SecurityBlockData d = getBlockData(probe);
                    if (d != null && (d.getType() == SecurityItemType.KEYPAD
                            || d.getType() == SecurityItemType.KEYCARD_READER
                            || d.getType() == SecurityItemType.RETINAL_SCANNER)) {
                        if (seenKeys.add(d.getLocationKey()) && findControlledDoors(probe).contains(bottom)) {
                            controllers.add(d);
                        }
                    }
                }
            }
        }
        return controllers;
    }

    public SecurityBlockData findControllingSecurityDevice(Block block) {
        List<SecurityBlockData> list = findControllingDevices(block);
        return list.isEmpty() ? null : list.get(0);
    }

    public SecurityBlockData findControllingKeypad(Block block) {
        for (SecurityBlockData d : findControllingDevices(block)) {
            if (d.getType() == SecurityItemType.KEYPAD) {
                return d;
            }
        }
        return null;
    }

    /**
     * Per-player door access check:
     * Only a player who has entered the right Keypad code (or is whitelisted on the Keypad,
     * or authorized on a non-Keypad controller / standalone Reinforced Door) can open or use the door!
     */
    public boolean canPlayerUseDoor(Player player, Block doorBlock) {
        if (player == null || doorBlock == null) return false;

        Block bottom = getDoorBottomHalf(doorBlock);
        List<SecurityBlockData> controllers = findControllingDevices(bottom);
        if (!controllers.isEmpty()) {
            UUID uuid = player.getUniqueId();
            for (SecurityBlockData ctrl : controllers) {
                if (ctrl.isCodeAuthorized(uuid) || ctrl.getWhitelist().contains(uuid)) {
                    return true;
                }
                if (ctrl.getType() == SecurityItemType.RETINAL_SCANNER && ctrl.isAuthorized(uuid)) {
                    return true;
                }
            }
            return false;
        }

        SecurityBlockData doorData = resolveDoorData(bottom);
        if (doorData != null && (doorData.getType() == SecurityItemType.REINFORCED_DOOR
                || doorData.getType() == SecurityItemType.REINFORCED_TRAPDOOR)) {
            return doorData.isAuthorized(player.getUniqueId());
        }
        return true;
    }

    /**
     * Returns a human-readable access reason ("Whitelisted", "Code Unlocked", "Keycard Unlocked", "Owner", etc.)
     * if `player` is allowed to open `doorBlock`, or null if access is denied.
     */
    public String getDoorAccessReason(Player player, Block doorBlock) {
        if (player == null || doorBlock == null) return null;

        Block bottom = getDoorBottomHalf(doorBlock);
        UUID uuid = player.getUniqueId();
        List<SecurityBlockData> controllers = findControllingDevices(bottom);
        if (!controllers.isEmpty()) {
            for (SecurityBlockData ctrl : controllers) {
                if (ctrl.getWhitelist().contains(uuid)) {
                    return "Whitelisted";
                }
                if (ctrl.isCodeAuthorized(uuid)) {
                    return switch (ctrl.getType()) {
                        case KEYCARD_READER -> "Keycard Unlocked";
                        case RETINAL_SCANNER -> "Retinal Unlocked";
                        default -> "Code Unlocked";
                    };
                }
                if (ctrl.getType() == SecurityItemType.RETINAL_SCANNER && ctrl.isAuthorized(uuid)) {
                    return ctrl.getOwnerUuid().equals(uuid) ? "Owner / Retinal" : "Whitelisted";
                }
            }
            return null;
        }

        SecurityBlockData doorData = resolveDoorData(bottom);
        if (doorData != null && (doorData.getType() == SecurityItemType.REINFORCED_DOOR
                || doorData.getType() == SecurityItemType.REINFORCED_TRAPDOOR)) {
            if (doorData.getWhitelist().contains(uuid)) return "Whitelisted";
            if (doorData.getOwnerUuid().equals(uuid)) return "Owner";
            return null;
        }
        return null;
    }

    /**
     * Immediately locks all controlled doors, unpowers the Keypad/Reader, and clears
     * both unlocked-by-code players and the whitelist so everyone must re-enter the code!
     */
    public void lockDeviceAndClearWhitelist(Block deviceBlock) {
        if (deviceBlock == null) return;
        SecurityBlockData data = getBlockData(deviceBlock);
        if (data != null) {
            data.clearCodeAuthorizations();
            data.getWhitelist().clear();
            saveAll();
        }
        if (deviceBlock.getBlockData() instanceof Powerable powerable && powerable.isPowered()) {
            powerable.setPowered(false);
            deviceBlock.setBlockData(powerable, false);
        }
        for (Block controlled : findControlledDoors(deviceBlock)) {
            forceCloseDoor(controlled);
        }
    }

    public boolean isDoorTemporarilyUnlocked(Block doorBlock) {
        if (doorBlock == null) return false;
        String key = normalizeDoorKey(doorBlock);
        Long until = unlockedDoors.get(key);
        if (until == null) return false;
        if (System.currentTimeMillis() <= until) {
            return true;
        }
        unlockedDoors.remove(key);
        return false;
    }

    public void grantTemporaryDoorWindow(Block doorBlock, long durationMs) {
        if (doorBlock == null) return;
        Block bottom = getDoorBottomHalf(doorBlock);
        unlockedDoors.put(normalizeDoorKey(bottom), System.currentTimeMillis() + durationMs);
    }

    public boolean isDoorSecurityLocked(Block block) {
        if (block == null || !(block.getBlockData() instanceof Openable)) return false;
        if (!isReinforcedDoor(block) && findControllingSecurityDevice(block) == null) {
            return false;
        }
        return !isDoorTemporarilyUnlocked(block);
    }

    /**
     * Checks if a vanilla redstone trigger (button, pressure plate, lever, wire, etc.)
     * is adjacent to (or sits beneath) a Reinforced Door or Keypad-locked door.
     */
    public boolean isNearSecurityLockedDoor(Block triggerBlock) {
        if (triggerBlock == null) return false;
        for (BlockFace face : ADJACENT_FACES) {
            Block adj = triggerBlock.getRelative(face);
            if (isDoorSecurityLocked(adj)) {
                return true;
            }
            // Pressure plates often sit 1 block above a block whose side touches a door
            if (face == BlockFace.DOWN) {
                for (BlockFace h : HORIZONTAL_FACES) {
                    if (isDoorSecurityLocked(adj.getRelative(h))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Sets open/closed state cleanly on BOTH bottom and top halves of a 2-block Door
     * (or on a TrapDoor/Gate) without triggering unwanted vanilla redstone overrides.
     */
    public void setDoorOpenState(Block block, boolean open) {
        if (block == null) return;
        Block bottom = getDoorBottomHalf(block);
        if (bottom.getBlockData() instanceof Openable bottomOpenable) {
            bottomOpenable.setOpen(open);
            bottom.setBlockData(bottomOpenable, false);
        }
        if (bottom.getBlockData() instanceof Door) {
            Block top = bottom.getRelative(BlockFace.UP);
            if (top.getType() == bottom.getType() && top.getBlockData() instanceof Openable topOpenable) {
                topOpenable.setOpen(open);
                top.setBlockData(topOpenable, false);
            }
        }
        SecurityBlockData doorData = resolveDoorData(bottom);
        if (doorData != null && plugin.getBlockDisplayManager() != null) {
            plugin.getBlockDisplayManager().syncBlockDisplay(bottom, doorData);
        }
    }

    public void toggleDoorManually(Player player, Block clickedDoor) {
        if (clickedDoor == null) return;
        Block bottom = getDoorBottomHalf(clickedDoor);
        if (!(bottom.getBlockData() instanceof Openable openable)) return;

        boolean nextOpen = !openable.isOpen();
        List<Block> targets = new ArrayList<>();
        targets.add(bottom);
        if (bottom.getBlockData() instanceof Door) {
            for (BlockFace h : HORIZONTAL_FACES) {
                Block twin = bottom.getRelative(h);
                if (twin.getType() == bottom.getType() && twin.getBlockData() instanceof Door) {
                    targets.add(getDoorBottomHalf(twin));
                }
            }
        }

        for (Block target : targets) {
            String dKey = normalizeDoorKey(target);
            if (nextOpen) {
                unlockedDoors.put(dKey, Long.MAX_VALUE);
            } else {
                unlockedDoors.remove(dKey);
            }
            setDoorOpenState(target, nextOpen);
        }

        Sound s = bottom.getType().name().contains("TRAPDOOR")
                ? (nextOpen ? Sound.BLOCK_IRON_TRAPDOOR_OPEN : Sound.BLOCK_IRON_TRAPDOOR_CLOSE)
                : (nextOpen ? Sound.BLOCK_IRON_DOOR_OPEN : Sound.BLOCK_IRON_DOOR_CLOSE);
        bottom.getWorld().playSound(bottom.getLocation(), s, 1.0f, 1.0f);
    }

    public void forceCloseDoor(Block block) {
        if (block == null) return;
        Block target = getDoorBottomHalf(block);
        if (target.getBlockData() instanceof Openable openable && openable.isOpen()) {
            setDoorOpenState(target, false);
        }
        unlockedDoors.remove(normalizeDoorKey(target));
    }

    public boolean verifyPin(Block block, String enteredPin) {
        SecurityBlockData data = getBlockData(block);
        if (data == null) return false;
        String expected = data.getPasscode();
        if (expected == null || expected.isEmpty()) {
            expected = "1337";
        }
        return enteredPin != null && enteredPin.equals(expected);
    }

    public boolean isLockedOut(Block block) {
        String key = toKey(block.getLocation());
        Long until = keypadLockouts.get(key);
        if (until == null) return false;
        if (System.currentTimeMillis() >= until) {
            keypadLockouts.remove(key);
            return false;
        }
        return true;
    }

    public long getLockoutRemainingSeconds(Block block) {
        Long until = keypadLockouts.get(toKey(block.getLocation()));
        if (until == null) return 0;
        return Math.max(0, (until - System.currentTimeMillis()) / 1000L);
    }

    public int recordFailedAttempt(Block block, Player player) {
        int max = plugin.getConfig().getInt("settings.max-passcode-attempts", 5);
        int lockSec = plugin.getConfig().getInt("settings.lockout-seconds", 30);
        int count = failedAttempts.merge(player.getUniqueId(), 1, Integer::sum);
        if (max > 0 && count >= max) {
            keypadLockouts.put(toKey(block.getLocation()), System.currentTimeMillis() + (lockSec * 1000L));
            failedAttempts.remove(player.getUniqueId());
        }
        return count;
    }

    public void resetAttempts(Player player) {
        failedAttempts.remove(player.getUniqueId());
    }

    /**
     * Activates authorized access on Keypad / Keycard Reader / Retinal Scanner:
     * unlocks and opens adjacent Reinforced / Keypad-locked doors (and double doors),
     * then automatically closes & re-locks them when the pulse finishes (unless toggled ON).
     */
    public void triggerRedstonePulse(Block block, boolean toggleMode) {
        triggerRedstonePulse(null, block, toggleMode);
    }

    /**
     * Activates authorized access on Keypad / Keycard Reader / Retinal Scanner:
     * - Persistently authorizes `actor` (the player who entered the code / scanned) on this controller
     * - Opens all controlled doors (updating BOTH door halves + double-door twins)
     * - Auto-closes after pulseTicks (unless Toggle Mode is on) while keeping `actor` unlocked to click the door directly!
     */
    public void triggerRedstonePulse(Player actor, Block block, boolean toggleMode) {
        if (block == null) return;
        int pulseTicks = plugin.getConfig().getInt("settings.keypad-pulse-ticks", 60);
        long pulseMs = (pulseTicks * 50L) + 250L;

        if (actor != null) {
            SecurityBlockData ctrlData = getBlockData(block);
            if (ctrlData != null) {
                ctrlData.authorizeCodePlayer(actor.getUniqueId());
                saveAll();
            }
        }

        if (block.getBlockData() instanceof Powerable powerable) {
            boolean nextState = toggleMode ? !powerable.isPowered() : true;
            powerable.setPowered(nextState);
            block.setBlockData(powerable, false);

            if (!toggleMode) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (block.getBlockData() instanceof Powerable p) {
                        p.setPowered(false);
                        block.setBlockData(p, false);
                    }
                }, pulseTicks);
            }
        }

        Set<Block> targetDoors = findControlledDoors(block);
        for (BlockFace face : ADJACENT_FACES) {
            Block adj = block.getRelative(face);
            if (adj.getType() == Material.REDSTONE_LAMP && adj.getBlockData() instanceof org.bukkit.block.data.Lightable lightable) {
                boolean nextLit = toggleMode ? !lightable.isLit() : true;
                lightable.setLit(nextLit);
                adj.setBlockData(lightable, true);
                if (!toggleMode) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (adj.getBlockData() instanceof org.bukkit.block.data.Lightable l) {
                            l.setLit(false);
                            adj.setBlockData(l, true);
                        }
                    }, pulseTicks);
                }
            }
        }

        for (Block doorBlock : targetDoors) {
            if (!(doorBlock.getBlockData() instanceof Openable openable)) continue;
            boolean nextOpen = toggleMode ? !openable.isOpen() : true;
            String dKey = normalizeDoorKey(doorBlock);

            if (nextOpen) {
                unlockedDoors.put(dKey, toggleMode ? Long.MAX_VALUE : (System.currentTimeMillis() + pulseMs));
            } else {
                unlockedDoors.remove(dKey);
            }

            setDoorOpenState(doorBlock, nextOpen);
            Sound doorSound = doorBlock.getType().name().contains("TRAPDOOR")
                    ? (nextOpen ? Sound.BLOCK_IRON_TRAPDOOR_OPEN : Sound.BLOCK_IRON_TRAPDOOR_CLOSE)
                    : (nextOpen ? Sound.BLOCK_IRON_DOOR_OPEN : Sound.BLOCK_IRON_DOOR_CLOSE);
            doorBlock.getWorld().playSound(doorBlock.getLocation(), doorSound, 1.0f, 1.0f);

            if (!toggleMode && nextOpen) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    unlockedDoors.remove(dKey);
                    if (doorBlock.getBlockData() instanceof Openable o && o.isOpen()) {
                        setDoorOpenState(doorBlock, false);
                        Sound closeSound = doorBlock.getType().name().contains("TRAPDOOR")
                                ? Sound.BLOCK_IRON_TRAPDOOR_CLOSE : Sound.BLOCK_IRON_DOOR_CLOSE;
                        doorBlock.getWorld().playSound(doorBlock.getLocation(), closeSound, 1.0f, 1.0f);
                    }
                }, pulseTicks);
            }
        }
    }

    public void processKeycardSwipe(Player player, Block readerBlock, int requiredLevel) {
        SecurityBlockData readerData = getBlockData(readerBlock);
        if (readerData == null) return;

        String sig = readerData.getOrCreateSignature();
        ItemStack hand = player.getInventory().getItemInMainHand();
        SecurityItemType itemType = plugin.getItemFactory().getType(hand);
        int cardLevel = itemType != null ? itemType.getKeycardLevel() : 0;

        if (cardLevel == 0) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>✘ Hold an authenticated SecurityCraft Keycard (Level " + requiredLevel + "+) in your hand to swipe!</red>"));
            player.playSound(readerBlock.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
            return;
        }

        boolean authed = plugin.getItemFactory().isKeycardAuthenticatedFor(hand, sig);
        boolean isOwner = readerData.getOwnerUuid().equals(player.getUniqueId());

        if (!authed) {
            if (isOwner) {
                ItemStack authedCard = plugin.getItemFactory().authenticateKeycard(hand, sig, readerData.getOwnerName());
                player.getInventory().setItemInMainHand(authedCard);
                saveAll();
                player.playSound(readerBlock.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 0.9f, 1.4f);

                if (cardLevel >= requiredLevel) {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<green>✔ Authenticated your Level " + cardLevel + " Keycard & unlocked the door for <aqua>" + player.getName() + "</aqua>!</green> <gray>(Still <red>LOCKED</red> for strangers — click Lock & Clear Whitelist in settings to reset.)</gray>"));
                    triggerRedstonePulse(player, readerBlock, false);
                } else {
                    player.sendMessage(MiniMessage.miniMessage().deserialize(
                            "<aqua>✔ Authenticated your Level " + cardLevel + " Keycard for this Reader! (Requires Level " + requiredLevel + "+ to open.)</aqua>"));
                }
            } else {
                player.playSound(readerBlock.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<red>✘ Unauthenticated Keycard! Crafted keycards must be swiped by <gold>"
                                + readerData.getOwnerName() + "</gold> on this Reader to authenticate first.</red>"));
            }
            return;
        }

        if (cardLevel >= requiredLevel) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Authenticated Keycard (Level " + cardLevel + ") accepted! Door unlocked for <aqua>" + player.getName() + "</aqua>.</green> <gray>(Still <red>LOCKED</red> for strangers!)</gray>"));
            player.playSound(readerBlock.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.8f);
            triggerRedstonePulse(player, readerBlock, false);
        } else {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>✘ Insufficient clearance! Your authenticated card is Level " + cardLevel
                            + " (Requires Level " + requiredLevel + ").</red>"));
            player.playSound(readerBlock.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
        }
    }

    // === UNIVERSAL BLOCK REMOVER (OP & STAFF LUCKPERMS ONLY) ===

    /**
     * Only Server OPs and Staff (LuckPerms `staff`/`admin`/`mod` groups or
     * `securitycraft.remover` / `securitycraft.staff` permissions) can use the Universal Block Remover.
     */
    public boolean canUseUniversalRemover(Player player) {
        if (player == null) return false;
        if (player.isOp()) return true;
        if (player.hasPermission("securitycraft.remover")
                || player.hasPermission("securitycraft.staff")
                || player.hasPermission("staff")
                || player.hasPermission("group.staff")
                || player.hasPermission("group.admin")
                || player.hasPermission("group.owner")
                || player.hasPermission("group.mod")
                || player.hasPermission("group.moderator")
                || player.hasPermission("group.helper")) {
            return true;
        }
        return hasLuckPermsStaffGroup(player);
    }

    private boolean hasLuckPermsStaffGroup(Player player) {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) return false;
        try {
            Class<?> providerCls = Class.forName("net.luckperms.api.LuckPermsProvider");
            Object lp = providerCls.getMethod("get").invoke(null);
            Object userManager = lp.getClass().getMethod("getUserManager").invoke(lp);
            Object user = userManager.getClass().getMethod("getUser", UUID.class).invoke(userManager, player.getUniqueId());
            if (user == null) return false;

            Object primary = user.getClass().getMethod("getPrimaryGroup").invoke(user);
            if (primary != null && isStaffGroupName(primary.toString())) {
                return true;
            }
            Object nodes = user.getClass().getMethod("getNodes").invoke(user);
            if (nodes instanceof Collection<?> col) {
                for (Object node : col) {
                    Object keyObj = node.getClass().getMethod("getKey").invoke(node);
                    Object valObj = node.getClass().getMethod("getValue").invoke(node);
                    if (keyObj != null && Boolean.TRUE.equals(valObj)) {
                        String key = keyObj.toString().toLowerCase(Locale.ROOT);
                        if (key.startsWith("group.")) {
                            String gName = key.substring("group.".length());
                            if (isStaffGroupName(gName)) {
                                return true;
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private boolean isStaffGroupName(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.equals("staff") || lower.contains("staff")
                || lower.equals("admin") || lower.equals("owner")
                || lower.equals("mod") || lower.equals("moderator") || lower.equals("helper");
    }

    /**
     * Dismantles ANY SecurityCraft block (including both halves of Reinforced Doors),
     * Keypad-locked vanilla doors, protected buttons, or blocks in a protected zone
     * when triggered by Right-Click or Left-Click with the Universal Block Remover.
     */
    public boolean dismantleWithUniversalRemover(Player player, Block clicked) {
        if (player == null || clicked == null) return false;

        if (!canUseUniversalRemover(player)) {
            long now = System.currentTimeMillis();
            if (now - removerWarnCooldown.getOrDefault(player.getUniqueId(), 0L) > 1000L) {
                removerWarnCooldown.put(player.getUniqueId(), now);
                player.playSound(clicked.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.8f, 0.7f);
                player.sendMessage(MiniMessage.miniMessage().deserialize(
                        "<red>✘ Only Server OPs and Staff (LuckPerms: <gold>staff</gold> / <gold>securitycraft.remover</gold>) can use the Universal Block Remover!</red>"));
            }
            return false;
        }

        SecurityBlockData data = resolveDoorData(clicked);
        if (data != null) {
            if (data.getType() == SecurityItemType.REINFORCED_DOOR || clicked.getBlockData() instanceof Door) {
                Block bottom = getDoorBottomHalf(clicked);
                Block top = bottom.getRelative(BlockFace.UP);
                forceCloseDoor(bottom);
                unregisterBlock(bottom);
                unregisterBlock(clicked);
                if (top.getType() == bottom.getType()) {
                    top.setType(Material.AIR, false);
                }
                bottom.setType(Material.AIR, false);
            } else {
                unregisterBlock(clicked);
                clicked.setType(Material.AIR, false);
            }
            clicked.getWorld().dropItemNaturally(clicked.getLocation().add(0.5, 0.5, 0.5),
                    plugin.getItemFactory().createItem(data.getType(), 1));
            player.playSound(clicked.getLocation(), Sound.BLOCK_ANVIL_BREAK, 0.6f, 1.5f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Removed <aqua>" + data.getType().getDisplayName() + "</aqua> (Owner: <gold>" + data.getOwnerName() + "</gold>).</green>"));
            return true;
        }

        SecurityBlockData controller = findControllingSecurityDevice(clicked);
        if (controller != null) {
            forceCloseDoor(clicked);
            if (clicked.getBlockData() instanceof Door) {
                Block bottom = getDoorBottomHalf(clicked);
                Block top = bottom.getRelative(BlockFace.UP);
                Collection<ItemStack> drops = bottom.getDrops();
                if (top.getType() == bottom.getType()) {
                    top.setType(Material.AIR, false);
                }
                bottom.setType(Material.AIR, false);
                for (ItemStack drop : drops) {
                    if (drop != null && drop.getType() != Material.AIR) {
                        bottom.getWorld().dropItemNaturally(bottom.getLocation().add(0.5, 0.5, 0.5), drop);
                    }
                }
            } else {
                Collection<ItemStack> drops = clicked.getDrops();
                clicked.setType(Material.AIR, false);
                for (ItemStack drop : drops) {
                    if (drop != null && drop.getType() != Material.AIR) {
                        clicked.getWorld().dropItemNaturally(clicked.getLocation().add(0.5, 0.5, 0.5), drop);
                    }
                }
            }
            player.playSound(clicked.getLocation(), Sound.BLOCK_ANVIL_BREAK, 0.6f, 1.5f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Removed protected door (Controlled by <gold>" + controller.getOwnerName() + "</gold>).</green>"));
            return true;
        }

        if (isProtectedButton(clicked) || isSupportingProtectedBlock(clicked) || isNearProtectedDoorOrButton(clicked)) {
            if (clicked.getType() == Material.BEDROCK) {
                player.sendMessage(MiniMessage.miniMessage().deserialize("<red>✘ Cannot remove natural Bedrock.</red>"));
                return false;
            }
            Collection<ItemStack> drops = clicked.getDrops(new ItemStack(Material.DIAMOND_PICKAXE));
            clicked.setType(Material.AIR, false);
            for (ItemStack drop : drops) {
                if (drop != null && drop.getType() != Material.AIR) {
                    clicked.getWorld().dropItemNaturally(clicked.getLocation().add(0.5, 0.5, 0.5), drop);
                }
            }
            player.playSound(clicked.getLocation(), Sound.BLOCK_ANVIL_BREAK, 0.6f, 1.5f);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<green>✔ Removed protected block with Universal Block Remover.</green>"));
            return true;
        }

        player.sendActionBar(MiniMessage.miniMessage().deserialize(
                "<yellow>Universal Block Remover: Click a SecurityCraft block, protected door/button, or surrounding block.</yellow>"));
        return false;
    }

    // === LASER PAIRING ===
    public void recalculateLaserLinks(Block newLaser, SecurityBlockData data) {
        int maxDist = plugin.getConfig().getInt("laser-block.max-distance", 25);
        Location start = newLaser.getLocation();
        String startKey = toKey(start);

        for (BlockFace face : ADJACENT_FACES) {
            for (int d = 2; d <= maxDist; d++) {
                Block candidate = newLaser.getRelative(face, d);
                SecurityBlockData candData = getBlockData(candidate);
                if (candData != null && candData.getType() == SecurityItemType.LASER_BLOCK) {
                    if (candData.isAuthorized(data.getOwnerUuid())) {
                        String endKey = toKey(candidate.getLocation());
                        String pairId = startKey + "->" + endKey;
                        activeLaserPairs.put(pairId, start);
                        laserPairEnds.put(pairId, candidate.getLocation());
                        break;
                    }
                }
                if (candidate.getType().isOccluding()) {
                    break;
                }
            }
        }
    }

    private void rebuildAllLaserPairs() {
        activeLaserPairs.clear();
        laserPairEnds.clear();
        for (SecurityBlockData data : blocks.values()) {
            if (data.getType() == SecurityItemType.LASER_BLOCK) {
                Location loc = fromKey(data.getLocationKey());
                if (loc != null) {
                    recalculateLaserLinks(loc.getBlock(), data);
                }
            }
        }
    }

    private void removeLaserPairsFor(String blockKey) {
        activeLaserPairs.keySet().removeIf(k -> k.startsWith(blockKey + "->") || k.endsWith("->" + blockKey));
        laserPairEnds.keySet().removeIf(k -> k.startsWith(blockKey + "->") || k.endsWith("->" + blockKey));
    }

    public Map<String, Location> getActiveLaserStarts() {
        return activeLaserPairs;
    }

    public Location getLaserEnd(String pairId) {
        return laserPairEnds.get(pairId);
    }

    // === PERSISTENT CCTV SYSTEM & CAMERA SESSIONS ===
    public void bindCamera(Player player, Block cameraBlock) {
        String key = toKey(cameraBlock.getLocation());
        List<String> list = boundCameras.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>());
        if (!list.contains(key)) {
            if (list.size() >= 18) list.remove(0);
            list.add(key);
            saveAll();
        }
    }

    public List<String> getBoundCameras(Player player) {
        return boundCameras.getOrDefault(player.getUniqueId(), Collections.emptyList());
    }

    /**
     * Returns ALL accessible CCTV cameras for this player: explicitly bound cameras PLUS
     * all placed Security Cameras they own or are whitelisted on!
     */
    public List<Block> getAccessibleCameras(Player player) {
        Map<String, Block> unique = new LinkedHashMap<>();

        for (String key : getBoundCameras(player)) {
            Location loc = fromKey(key);
            SecurityBlockData d = getBlockDataByKey(key);
            if (loc != null && d != null && d.getType() == SecurityItemType.SECURITY_CAMERA) {
                unique.put(key, loc.getBlock());
            }
        }

        for (SecurityBlockData d : blocks.values()) {
            if (d.getType() == SecurityItemType.SECURITY_CAMERA
                    && d.isAuthorized(player.getUniqueId())) {
                Location loc = fromKey(d.getLocationKey());
                if (loc != null) {
                    unique.putIfAbsent(d.getLocationKey(), loc.getBlock());
                }
            }
        }
        return new ArrayList<>(unique.values());
    }

    public String getCameraDisplayName(Block cameraBlock, int index) {
        SecurityBlockData data = getBlockData(cameraBlock);
        if (data != null && data.getLabel() != null && !data.getLabel().isEmpty()) {
            return data.getLabel();
        }
        return "CAM-" + String.format("%02d", index + 1) + " (" + cameraBlock.getX() + ", " + cameraBlock.getY() + ", " + cameraBlock.getZ() + ")";
    }

    public void setCameraLabel(Block cameraBlock, String label) {
        SecurityBlockData data = getBlockData(cameraBlock);
        if (data != null && data.getType() == SecurityItemType.SECURITY_CAMERA) {
            data.setLabel(label);
            saveAll();
        }
    }

    public int getCctvRoamRadius() {
        if (!plugin.getConfig().getBoolean("cctv.allow-avatar-roaming", false)) {
            return 0;
        }
        return Math.max(0, plugin.getConfig().getInt("cctv.roam-radius", 0));
    }

    public Location getCameraLensLocation(Block cameraBlock) {
        SecurityBlockData camData = getBlockData(cameraBlock);
        Location lensLoc = cameraBlock.getLocation().add(0.5, 0.5, 0.5);
        float yaw = camData != null ? camData.getYaw() : 0f;
        float pitch = camData != null ? camData.getPitch() : 15f;

        if (cameraBlock.getBlockData() instanceof Directional dir) {
            Vector offset = dir.getFacing().getDirection().multiply(0.62);
            lensLoc.add(offset);
        }
        lensLoc.setYaw(yaw);
        lensLoc.setPitch(pitch);
        return lensLoc;
    }

    public Location getCameraSpawnLocation(Player player, Block cameraBlock) {
        Location eyeLens = getCameraLensLocation(cameraBlock);
        double eyeHeight = player != null ? player.getEyeHeight() : 1.62;
        return eyeLens.subtract(0, eyeHeight, 0);
    }

    private void saveCurrentCameraOrientation(Player player) {
        CameraSession session = cameraSessions.get(player.getUniqueId());
        if (session == null || session.cameraKey == null) return;
        SecurityBlockData camData = getBlockDataByKey(session.cameraKey);
        if (camData != null && camData.getType() == SecurityItemType.SECURITY_CAMERA) {
            camData.setYaw(player.getLocation().getYaw());
            camData.setPitch(player.getLocation().getPitch());
        }
    }

    private UUID spawnBodyDecoy(Player player, Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        ArmorStand decoy = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        decoy.setGravity(false);
        decoy.setBasePlate(false);
        decoy.setArms(true);
        decoy.setInvulnerable(true);
        decoy.setSilent(true);
        decoy.setCanPickupItems(false);
        decoy.setCustomNameVisible(true);
        decoy.customName(MiniMessage.miniMessage().deserialize(
                "<aqua>📹 " + player.getName() + " <gray>(CCTV)</gray></aqua>"));

        EntityEquipment eq = decoy.getEquipment();
        if (eq != null) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta sm) {
                sm.setOwningPlayer(player);
                head.setItemMeta(sm);
            }
            eq.setHelmet(head);
            if (player.getInventory().getChestplate() != null) eq.setChestplate(player.getInventory().getChestplate().clone());
            if (player.getInventory().getLeggings() != null) eq.setLeggings(player.getInventory().getLeggings().clone());
            if (player.getInventory().getBoots() != null) eq.setBoots(player.getInventory().getBoots().clone());
            eq.setItemInMainHand(player.getInventory().getItemInMainHand().clone());
        }
        return decoy.getUniqueId();
    }

    private ArmorStand spawnCameraLensEntity(Location lensLoc) {
        if (lensLoc == null || lensLoc.getWorld() == null) return null;
        ArmorStand stand = (ArmorStand) lensLoc.getWorld().spawnEntity(lensLoc, EntityType.ARMOR_STAND);
        stand.setInvisible(true);
        stand.setMarker(true);
        stand.setSmall(true);
        stand.setGravity(false);
        stand.setBasePlate(false);
        stand.setInvulnerable(true);
        stand.setSilent(true);
        stand.setRotation(lensLoc.getYaw(), lensLoc.getPitch());
        return stand;
    }

    private void removeEntityByUuid(UUID id) {
        if (id == null) return;
        Entity e = Bukkit.getEntity(id);
        if (e != null) {
            e.remove();
            return;
        }
        for (World w : Bukkit.getWorlds()) {
            for (ArmorStand as : w.getEntitiesByClass(ArmorStand.class)) {
                if (as.getUniqueId().equals(id)) {
                    as.remove();
                    return;
                }
            }
        }
    }

    public boolean isDecoyEntity(UUID id) {
        if (id == null) return false;
        for (CameraSession s : cameraSessions.values()) {
            if (id.equals(s.decoyEntityId) || id.equals(s.cameraEntityId)) {
                return true;
            }
        }
        return false;
    }

    public void startCameraView(Player player, Block cameraBlock) {
        if (cameraBlock == null || cameraBlock.getWorld() == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize("<red>✘ That camera's world is not loaded.</red>"));
            return;
        }
        cameraBlock.getChunk().load();

        List<Block> cams = getAccessibleCameras(player);
        int idx = 0;
        String targetKey = toKey(cameraBlock.getLocation());
        for (int i = 0; i < cams.size(); i++) {
            if (toKey(cams.get(i).getLocation()).equals(targetKey)) {
                idx = i;
                break;
            }
        }

        CameraSession session = cameraSessions.get(player.getUniqueId());
        boolean crossWorld = !Objects.equals(player.getWorld().getUID(), cameraBlock.getWorld().getUID());
        Location spawnLoc = getCameraSpawnLocation(player, cameraBlock);

        int roamRadius = getCctvRoamRadius();
        if (session == null) {
            Location returnLoc = player.getLocation().clone();
            float savedFlySpeed = player.getFlySpeed() > 0.001f ? player.getFlySpeed() : 0.1f;
            UUID decoyId = spawnBodyDecoy(player, returnLoc);
            session = new CameraSession(returnLoc, player.getGameMode(), savedFlySpeed, decoyId, targetKey, idx, true);
            cameraSessions.put(player.getUniqueId(), session);
            player.setGameMode(GameMode.SPECTATOR);
        } else {
            saveCurrentCameraOrientation(player);
            player.setSpectatorTarget(null);
            removeEntityByUuid(session.cameraEntityId);
            session.cameraEntityId = null;
            session.cameraKey = targetKey;
            session.cameraIndex = idx;
        }

        if (roamRadius == 0) {
            player.setFlySpeed(0.0f);
        } else {
            player.setFlySpeed(session.returnFlySpeed > 0.001f ? session.returnFlySpeed : 0.1f);
        }

        session.switchingUntilMs = System.currentTimeMillis() + (crossWorld ? 1200L : 500L);
        player.teleport(spawnLoc);

        if (session.nightVision) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 20 * 600, 0, true, false, false));
        }

        String label = getCameraDisplayName(cameraBlock, idx);
        int total = Math.max(1, cams.size());
        String moveHint = roamRadius > 0
                ? "<green>Look & Move (WASD) to move around feed (max " + roamRadius + "m)</green>"
                : "<green>Move mouse/screen to rotate camera 360°</green>";
        player.playSound(spawnLoc, Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 1.8f);
        player.sendMessage(MiniMessage.miniMessage().deserialize(
                "<aqua>📹 CCTV View [<gold>" + (idx + 1) + "/" + total + "</gold> • <gray>" + cameraBlock.getWorld().getName()
                        + "</gray>]: <white>" + label + "</white> • "
                        + moveHint + " | <yellow>Click/Scroll: Switch Cam</yellow> | <gray>Sneak: Exit</gray></aqua>"));
    }

    public void cycleCameraView(Player player, int delta) {
        CameraSession session = cameraSessions.get(player.getUniqueId());
        if (session == null) return;
        List<Block> cams = getAccessibleCameras(player);
        if (cams.isEmpty()) {
            exitCameraView(player);
            return;
        }
        int nextIdx = Math.floorMod(session.cameraIndex + delta, cams.size());
        startCameraView(player, cams.get(nextIdx));
    }

    public void toggleCameraNightVision(Player player) {
        CameraSession session = cameraSessions.get(player.getUniqueId());
        if (session == null) return;
        session.nightVision = !session.nightVision;
        if (session.nightVision) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 20 * 600, 0, true, false, false));
            player.sendActionBar(MiniMessage.miniMessage().deserialize("<green>◉ CCTV Night Vision ON</green>"));
        } else {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
            player.sendActionBar(MiniMessage.miniMessage().deserialize("<gray>○ CCTV Night Vision OFF</gray>"));
        }
    }

    public boolean isInCameraView(Player player) {
        return cameraSessions.containsKey(player.getUniqueId());
    }

    public CameraSession getCameraSession(Player player) {
        return cameraSessions.get(player.getUniqueId());
    }

    public Set<UUID> getActiveCameraViewers() {
        return cameraSessions.keySet();
    }

    public void exitCameraView(Player player) {
        saveCurrentCameraOrientation(player);
        CameraSession session = cameraSessions.remove(player.getUniqueId());
        if (session != null) {
            saveAll();
            player.setSpectatorTarget(null);
            removeEntityByUuid(session.cameraEntityId);
            removeEntityByUuid(session.decoyEntityId);
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
            player.setFallDistance(0f);
            if (session.returnLocation != null && session.returnLocation.getWorld() != null) {
                player.teleport(session.returnLocation);
            }
            player.setGameMode(session.returnGameMode);
            player.setFlySpeed(session.returnFlySpeed > 0.001f ? session.returnFlySpeed : 0.1f);
            player.setFallDistance(0f);
            player.sendMessage(MiniMessage.miniMessage().deserialize("<gray>Disconnected from CCTV feed.</gray>"));
        }
    }

    public void restoreAllCameraSessions() {
        for (UUID uuid : new ArrayList<>(cameraSessions.keySet())) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) {
                exitCameraView(p);
            } else {
                CameraSession session = cameraSessions.remove(uuid);
                if (session != null) {
                    removeEntityByUuid(session.cameraEntityId);
                    removeEntityByUuid(session.decoyEntityId);
                }
            }
        }
        cameraSessions.clear();
    }

    // === MINE REMOTE ACCESS TOOL ===
    public void bindMine(Player player, Block mineBlock) {
        String key = toKey(mineBlock.getLocation());
        List<String> list = boundMines.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>());
        if (!list.contains(key)) {
            if (list.size() >= 6) list.remove(0);
            list.add(key);
        }
    }

    public List<String> getBoundMines(Player player) {
        return boundMines.getOrDefault(player.getUniqueId(), Collections.emptyList());
    }

    // === USERNAME LOGGER RECORDING & AUTO-ARCHIVE ===
    private static final java.time.format.DateTimeFormatter LOGGER_TS_FMT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public void recordUsernameLog(SecurityBlockData data, String playerName) {
        if (data == null || playerName == null) return;
        String entry = playerName + " @ " + java.time.LocalDateTime.now().format(LOGGER_TS_FMT);
        data.addLog(entry);
        int maxActive = Math.max(0, plugin.getConfig().getInt("username-logger.max-active-entries", 54));
        int archiveHours = Math.max(0, plugin.getConfig().getInt("username-logger.archive-after-hours", 24));
        data.archiveLogsIfNeeded(maxActive, archiveHours);
        saveAll();
    }

    public boolean archiveOldLoggerEntries(SecurityBlockData data) {
        if (data == null) return false;
        int maxActive = Math.max(0, plugin.getConfig().getInt("username-logger.max-active-entries", 54));
        int archiveHours = Math.max(0, plugin.getConfig().getInt("username-logger.archive-after-hours", 24));
        if (data.archiveLogsIfNeeded(maxActive, archiveHours)) {
            saveAll();
            return true;
        }
        return false;
    }

    // === PERSISTENCE (blocks.yml) ===
    public void saveAll() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, SecurityBlockData> entry : blocks.entrySet()) {
            String path = "blocks." + entry.getKey().replace(".", "_dot_");
            SecurityBlockData d = entry.getValue();
            yaml.set(path + ".loc", d.getLocationKey());
            yaml.set(path + ".type", d.getType().getId());
            yaml.set(path + ".ownerUuid", d.getOwnerUuid().toString());
            yaml.set(path + ".ownerName", d.getOwnerName());
            if (d.getPasscode() != null) yaml.set(path + ".passcode", d.getPasscode());
            if (d.getSignature() != null) yaml.set(path + ".signature", d.getSignature());
            if (d.getLabel() != null) yaml.set(path + ".label", d.getLabel());
            yaml.set(path + ".yaw", d.getYaw());
            yaml.set(path + ".pitch", d.getPitch());
            yaml.set(path + ".requiredLevel", d.getRequiredLevel());
            yaml.set(path + ".armed", d.isArmed());
            yaml.set(path + ".toggleMode", d.isToggleMode());

            List<String> wl = new ArrayList<>();
            for (UUID u : d.getWhitelist()) wl.add(u.toString());
            yaml.set(path + ".whitelist", wl);

            List<String> unlocked = new ArrayList<>();
            for (UUID u : d.getCodeAuthorizedPlayers()) unlocked.add(u.toString());
            yaml.set(path + ".unlockedPlayers", unlocked);

            yaml.set(path + ".logs", d.getAccessLogs());
            if (!d.getArchivedLogs().isEmpty()) {
                yaml.set(path + ".archivedLogs", d.getArchivedLogs());
            }
        }

        for (Map.Entry<UUID, List<String>> entry : boundCameras.entrySet()) {
            yaml.set("cctv." + entry.getKey(), entry.getValue());
        }

        try {
            yaml.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save blocks.yml: " + e.getMessage());
        }
    }

    public void loadAll() {
        blocks.clear();
        boundCameras.clear();
        if (!dataFile.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection sec = yaml.getConfigurationSection("blocks");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection b = sec.getConfigurationSection(key);
                if (b == null) continue;
                String locKey = b.getString("loc");
                SecurityItemType type = SecurityItemType.fromId(b.getString("type"));
                String ownerStr = b.getString("ownerUuid");
                String ownerName = b.getString("ownerName", "Unknown");
                if (locKey == null || type == null || ownerStr == null) continue;

                try {
                    UUID ownerUuid = UUID.fromString(ownerStr);
                    SecurityBlockData data = new SecurityBlockData(locKey, type, ownerUuid, ownerName);
                    data.setPasscode(b.getString("passcode", null));
                    data.setSignature(b.getString("signature", null));
                    if (type == SecurityItemType.KEYCARD_READER) data.getOrCreateSignature();
                    data.setLabel(b.getString("label", null));
                    data.setYaw((float) b.getDouble("yaw", 0.0));
                    data.setPitch((float) b.getDouble("pitch", 15.0));
                    data.setRequiredLevel(b.getInt("requiredLevel", 1));
                    data.setArmed(b.getBoolean("armed", true));
                    data.setToggleMode(b.getBoolean("toggleMode", false));
                    for (String w : b.getStringList("whitelist")) {
                        try { data.getWhitelist().add(UUID.fromString(w)); } catch (IllegalArgumentException ignored) {}
                    }
                    for (String u : b.getStringList("unlockedPlayers")) {
                        try { data.getCodeAuthorizedPlayers().add(UUID.fromString(u)); } catch (IllegalArgumentException ignored) {}
                    }
                    data.getAccessLogs().addAll(b.getStringList("logs"));
                    data.getArchivedLogs().addAll(b.getStringList("archivedLogs"));
                    blocks.put(locKey, data);
                } catch (IllegalArgumentException ignored) {}
            }
        }

        ConfigurationSection cctvSec = yaml.getConfigurationSection("cctv");
        if (cctvSec != null) {
            for (String uuidStr : cctvSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    boundCameras.put(uuid, new ArrayList<>(cctvSec.getStringList(uuidStr)));
                } catch (IllegalArgumentException ignored) {}
            }
        }

        Bukkit.getScheduler().runTaskLater(plugin, this::rebuildAllLaserPairs, 20L);
        plugin.getLogger().info("Loaded " + blocks.size() + " SecurityCraft blocks from blocks.yml.");
    }
}

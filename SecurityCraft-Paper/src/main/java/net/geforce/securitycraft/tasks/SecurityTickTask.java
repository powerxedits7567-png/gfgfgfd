package net.geforce.securitycraft.tasks;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.BlockDataManager;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.items.SecurityItemType;
import net.geforce.securitycraft.util.VersionCompat;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Main SecurityCraft tick loop (runs every 2 ticks / 10Hz):
 * - Renders Laser Block particle beams & zaps intruders
 * - Operates Sentry Turrets & I.M.S. launchers
 * - Operates Trophy System projectile interception
 * - Operates Username Loggers, Claymores & Inventory Scanners
 * - Sounds Security Alarms when redstone-powered
 */
public class SecurityTickTask extends BukkitRunnable {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final SecurityCraftPaper plugin;
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();
    private int tickCounter = 0;

    public SecurityTickTask(SecurityCraftPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        tickCounter++;
        long now = System.currentTimeMillis();

        // 1. Render Laser Beams every 2 ticks
        for (Map.Entry<String, Location> entry : plugin.getBlockDataManager().getActiveLaserStarts().entrySet()) {
            Location startLoc = entry.getValue();
            Location endLoc = plugin.getBlockDataManager().getLaserEnd(entry.getKey());
            if (startLoc == null || endLoc == null || startLoc.getWorld() == null) continue;
            if (!startLoc.getWorld().isChunkLoaded(startLoc.getBlockX() >> 4, startLoc.getBlockZ() >> 4)) continue;

            Location start = startLoc.clone().add(0.5, 0.5, 0.5);
            Location end = endLoc.clone().add(0.5, 0.5, 0.5);
            Vector dir = end.toVector().subtract(start.toVector());
            double len = dir.length();
            if (len <= 0 || len > 30) continue;
            dir.normalize().multiply(0.45);

            Location cur = start.clone();
            double walked = 0;
            SecurityBlockData laserData = plugin.getBlockDataManager().getBlockData(startLoc);

            while (walked < len) {
                VersionCompat.spawnRedstoneDust(cur.getWorld(), cur, Color.fromRGB(255, 25, 25), 1.15f);

                for (Entity e : cur.getWorld().getNearbyEntities(BoundingBox.of(cur, 0.35, 0.35, 0.35))) {
                    if (e instanceof Player p && !plugin.getBlockDataManager().isInCameraView(p)) {
                        if (laserData != null && !laserData.isAuthorized(p.getUniqueId())) {
                            if (now - cooldowns.getOrDefault("laser_" + p.getUniqueId(), 0L) > 1000L) {
                                cooldowns.put("laser_" + p.getUniqueId(), now);
                                plugin.getBlockDataManager().triggerRedstonePulse(startLoc.getBlock(), false);
                                plugin.getBlockDataManager().triggerRedstonePulse(endLoc.getBlock(), false);
                                if (plugin.getConfig().getBoolean("laser-block.damage-intruders", true)) {
                                    p.damage(plugin.getConfig().getDouble("laser-block.damage-amount", 4.0));
                                }
                                p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 2.0f);
                                p.sendMessage(MiniMessage.miniMessage().deserialize(
                                        "<red>⚠ ALARM: You tripped a SecurityCraft Laser Beam!</red>"));
                            }
                        }
                    }
                }
                cur.add(dir);
                walked += 0.45;
            }
        }

        // 2. Run slower block scanners/turrets/alarms & CCTV HUD every 10 ticks (0.5s)
        if (tickCounter % 5 != 0) return;

        // Live CCTV HUD for active viewers
        for (UUID viewerId : plugin.getBlockDataManager().getActiveCameraViewers()) {
            Player viewer = org.bukkit.Bukkit.getPlayer(viewerId);
            if (viewer == null || !viewer.isOnline()) continue;
            var session = plugin.getBlockDataManager().getCameraSession(viewer);
            if (session == null) continue;
            Location camLoc = BlockDataManager.fromKey(session.cameraKey);
            if (camLoc == null || camLoc.getWorld() == null) continue;
            var cams = plugin.getBlockDataManager().getAccessibleCameras(viewer);
            String label = plugin.getBlockDataManager().getCameraDisplayName(camLoc.getBlock(), session.cameraIndex);
            String camModeHint = plugin.getBlockDataManager().getCctvRoamRadius() > 0
                    ? "Move/Look: Free Cam"
                    : "Look: Rotate Cam 360°";
            viewer.sendActionBar(MiniMessage.miniMessage().deserialize(
                    "<aqua>📹 CCTV [<gold>" + (session.cameraIndex + 1) + "/" + Math.max(1, cams.size()) + "</gold> • <gray>" + camLoc.getWorld().getName() + "</gray>] "
                            + "<white>" + label + "</white> <gray>| " + camModeHint + " | Click: Switch | Sneak: Exit</gray>"));
        }

        for (SecurityBlockData data : plugin.getBlockDataManager().getAllBlocks()) {
            Location loc = BlockDataManager.fromKey(data.getLocationKey());
            if (loc == null || loc.getWorld() == null) continue;
            if (!loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) continue;
            Block block = loc.getBlock();

            switch (data.getType()) {
                case ALARM -> {
                    if (block.isBlockIndirectlyPowered() || block.isBlockPowered()) {
                        loc.getWorld().playSound(loc, Sound.BLOCK_NOTE_BLOCK_PLING, 2.0f, 1.8f);
                        VersionCompat.spawnRedstoneDust(loc.getWorld(), loc.clone().add(0.5, 1.2, 0.5),
                                Color.fromRGB(255, 0, 0), 2.0f);
                    }
                }
                case USERNAME_LOGGER -> {
                    for (Entity e : loc.getWorld().getNearbyEntities(loc.clone().add(0.5, 0.5, 0.5), 5, 4, 5)) {
                        if (e instanceof Player p && !plugin.getBlockDataManager().isInCameraView(p) && !data.isAuthorized(p.getUniqueId())) {
                            String coolKey = "log_" + data.getLocationKey() + "_" + p.getUniqueId();
                            if (now - cooldowns.getOrDefault(coolKey, 0L) > 15000L) {
                                cooldowns.put(coolKey, now);
                                plugin.getBlockDataManager().recordUsernameLog(data, p.getName());
                            }
                        }
                    }
                }
                case CLAYMORE -> {
                    for (Entity e : loc.getWorld().getNearbyEntities(loc.clone().add(0.5, 0.5, 0.5), 2.5, 2.0, 2.5)) {
                        if (e instanceof Player p && !plugin.getBlockDataManager().isInCameraView(p)
                                && !data.isAuthorized(p.getUniqueId())) {
                            block.setType(Material.AIR);
                            plugin.getBlockDataManager().unregisterBlock(block);
                            VersionCompat.spawnExplosionParticle(loc.getWorld(), loc.clone().add(0.5, 0.5, 0.5));
                            loc.getWorld().createExplosion(loc.clone().add(0.5, 0.5, 0.5), 3.5f, false, false);
                            break;
                        }
                    }
                }
                case SENTRY -> {
                    String coolKey = "sentry_" + data.getLocationKey();
                    if (now - cooldowns.getOrDefault(coolKey, 0L) < 1200L) continue;
                    BlockFace facing = (block.getBlockData() instanceof Directional dir)
                            ? dir.getFacing() : BlockFace.UP;
                    Location center = loc.clone().add(0.5, 0.5, 0.5);
                    Vector faceDir = facing.getDirection();

                    for (Entity e : loc.getWorld().getNearbyEntities(center, 12, 10, 12)) {
                        boolean hostileMob = e instanceof Monster;
                        boolean intruder = e instanceof Player p && !plugin.getBlockDataManager().isInCameraView(p)
                                && !data.isAuthorized(p.getUniqueId());
                        if (!hostileMob && !intruder) continue;

                        Location targetCenter = e.getLocation().add(0, Math.max(0.5, e.getHeight() * 0.55), 0);
                        Vector centerToTarget = targetCenter.toVector().subtract(center.toVector());
                        if (centerToTarget.lengthSquared() < 0.04) continue;

                        // Directional turrets (ceiling DOWN or wall N/S/E/W) aim out their open hemisphere
                        if (facing != BlockFace.UP) {
                            if (centerToTarget.clone().normalize().dot(faceDir) < -0.15) {
                                continue;
                            }
                        }

                        Location fireFrom;
                        if (facing == BlockFace.UP) {
                            if (block.getRelative(BlockFace.UP).isPassable()) {
                                fireFrom = loc.clone().add(0.5, 1.15, 0.5);
                            } else {
                                Vector flat = centerToTarget.clone().setY(0);
                                if (flat.lengthSquared() < 0.01) continue;
                                fireFrom = center.clone().add(flat.normalize().multiply(0.68));
                            }
                        } else {
                            if (!block.getRelative(facing).isPassable()) continue;
                            fireFrom = center.clone().add(faceDir.clone().multiply(0.68));
                        }

                        Vector rawAim = targetCenter.toVector().subtract(fireFrom.toVector());
                        double dist = rawAim.length();
                        if (dist < 0.2) continue;
                        Vector rayDir = rawAim.clone().normalize();

                        // Verify unobstructed line of sight from turret muzzle so arrows never fire into walls/ceilings
                        if (dist > 0.8) {
                            var hit = loc.getWorld().rayTraceBlocks(fireFrom, rayDir, dist - 0.35, FluidCollisionMode.NEVER, true);
                            if (hit != null && hit.getHitBlock() != null) {
                                continue;
                            }
                        }

                        Vector vel = rawAim.clone();
                        vel.setY(vel.getY() + dist * 0.032);
                        vel.normalize().multiply(2.4);

                        cooldowns.put(coolKey, now);
                        Arrow arrow = loc.getWorld().spawnArrow(fireFrom, vel, 2.4f, 0.6f);
                        arrow.setPickupStatus(Arrow.PickupStatus.DISALLOWED);
                        loc.getWorld().playSound(fireFrom, Sound.ENTITY_SKELETON_SHOOT, 1.0f, 1.4f);
                        break;
                    }
                }
                case IMS -> {
                    String coolKey = "ims_" + data.getLocationKey();
                    if (now - cooldowns.getOrDefault(coolKey, 0L) < 2500L) continue;
                    for (Entity e : loc.getWorld().getNearbyEntities(loc.clone().add(0.5, 0.5, 0.5), 10, 6, 10)) {
                        if ((e instanceof Monster) || (e instanceof Player p && !plugin.getBlockDataManager().isInCameraView(p)
                                && !data.isAuthorized(p.getUniqueId()))) {
                            cooldowns.put(coolKey, now);
                            Location strikeLoc = e.getLocation().add(0, 0.5, 0);
                            VersionCompat.spawnExplosionParticle(loc.getWorld(), strikeLoc);
                            loc.getWorld().createExplosion(strikeLoc, 2.2f, false, false);
                            loc.getWorld().playSound(loc, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0f, 0.8f);
                            break;
                        }
                    }
                }
                case TROPHY_SYSTEM -> {
                    for (Entity e : loc.getWorld().getNearbyEntities(loc.clone().add(0.5, 0.5, 0.5), 8, 8, 8)) {
                        if (e instanceof Projectile proj && !proj.isDead()) {
                            VersionCompat.spawnSmokeParticle(loc.getWorld(), proj.getLocation(), 5);
                            loc.getWorld().playSound(proj.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 2.0f);
                            proj.remove();
                        }
                    }
                }
                case INVENTORY_SCANNER -> {
                    for (Entity e : loc.getWorld().getNearbyEntities(loc.clone().add(0.5, 0.5, 0.5), 2.5, 2.0, 2.5)) {
                        if (e instanceof Player p && !plugin.getBlockDataManager().isInCameraView(p)
                                && !data.isAuthorized(p.getUniqueId())) {
                            String coolKey = "invscan_" + data.getLocationKey() + "_" + p.getUniqueId();
                            if (now - cooldowns.getOrDefault(coolKey, 0L) > 3000L) {
                                boolean hasContraband = p.getInventory().contains(Material.TNT)
                                        || p.getInventory().contains(Material.FLINT_AND_STEEL)
                                        || p.getInventory().contains(Material.END_CRYSTAL);
                                if (hasContraband) {
                                    cooldowns.put(coolKey, now);
                                    loc.getWorld().playSound(loc, Sound.BLOCK_NOTE_BLOCK_BASS, 1.2f, 0.5f);
                                    p.sendMessage(MiniMessage.miniMessage().deserialize(
                                            "<red>⚠ [Inventory Scanner] Contraband detected! Alarm triggered.</red>"));
                                    plugin.getBlockDataManager().triggerRedstonePulse(block, false);
                                }
                            }
                        }
                    }
                }
                default -> {}
            }
        }
    }
}

package net.geforce.securitycraft.listeners;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.geforce.securitycraft.data.SecurityBlockData;
import net.geforce.securitycraft.items.SecurityItemType;
import net.geforce.securitycraft.util.VersionCompat;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles movement-based traps, biometric retinal scanners, cage traps,
 * fake water/lava, and cross-world Body Decoy CCTV camera view lock/switching/exit.
 */
public class TrapAndSensorListener implements Listener {

    private final SecurityCraftPaper plugin;
    private final Map<UUID, Long> scannerCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cctvClickCooldown = new ConcurrentHashMap<>();

    public TrapAndSensorListener(SecurityCraftPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();

        // Allow viewer to look around 360° & move freely around the Security Camera within cctv.roam-radius
        if (plugin.getBlockDataManager().isInCameraView(player)) {
            var session = plugin.getBlockDataManager().getCameraSession(player);
            if (session == null || System.currentTimeMillis() < session.switchingUntilMs) {
                return;
            }
            Location camLoc = net.geforce.securitycraft.data.BlockDataManager.fromKey(session.cameraKey);
            if (camLoc != null && camLoc.getWorld() != null && event.getTo() != null) {
                if (!Objects.equals(event.getTo().getWorld(), camLoc.getWorld())) {
                    Location spawnLoc = plugin.getBlockDataManager().getCameraSpawnLocation(player, camLoc.getBlock());
                    event.setTo(spawnLoc);
                    return;
                }
                int roamRadius = plugin.getBlockDataManager().getCctvRoamRadius();
                Location camLens = plugin.getBlockDataManager().getCameraLensLocation(camLoc.getBlock());
                Location targetEye = event.getTo().clone().add(0, player.getEyeHeight(), 0);
                double distSq = targetEye.distanceSquared(camLens);

                if (roamRadius <= 0) {
                    if (player.getFlySpeed() > 0.001f) {
                        player.setFlySpeed(0.0f);
                    }
                    if (distSq > 0.0001) {
                        Location anchor = camLens.clone().subtract(0, player.getEyeHeight(), 0);
                        anchor.setYaw(event.getTo().getYaw());
                        anchor.setPitch(event.getTo().getPitch());
                        event.setTo(anchor);
                    }
                } else if (distSq > (double) roamRadius * roamRadius) {
                    org.bukkit.util.Vector offset = targetEye.toVector().subtract(camLens.toVector())
                            .normalize().multiply(roamRadius);
                    Location clamped = camLens.clone().add(offset).subtract(0, player.getEyeHeight(), 0);
                    clamped.setYaw(event.getTo().getYaw());
                    clamped.setPitch(event.getTo().getPitch());
                    event.setTo(clamped);
                    player.sendActionBar(MiniMessage.miniMessage().deserialize(
                            "<yellow>📹 Max CCTV camera range (<gold>" + roamRadius + " blocks</gold>) reached!</yellow>"));
                }
            }
            return;
        }

        // 1. Retinal Scanner check when player rotates head
        if (event.getFrom().getYaw() != event.getTo().getYaw() || event.getFrom().getPitch() != event.getTo().getPitch()) {
            long now = System.currentTimeMillis();
            if (now - scannerCooldowns.getOrDefault(player.getUniqueId(), 0L) > 1200L) {
                RayTraceResult result = player.getWorld().rayTraceBlocks(
                        player.getEyeLocation(), player.getEyeLocation().getDirection(), 4.0);
                if (result != null && result.getHitBlock() != null) {
                    Block hit = result.getHitBlock();
                    SecurityBlockData scanData = plugin.getBlockDataManager().getBlockData(hit);
                    if (scanData != null && scanData.getType() == SecurityItemType.RETINAL_SCANNER) {
                        scannerCooldowns.put(player.getUniqueId(), now);
                        if (scanData.isAuthorized(player.getUniqueId())) {
                            plugin.getBlockDataManager().triggerRedstonePulse(player, hit, false);
                            player.playSound(hit.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.8f);
                            player.sendActionBar(MiniMessage.miniMessage().deserialize("<green>✔ Retinal scan verified!</green>"));
                        } else {
                            player.playSound(hit.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.5f);
                            player.sendActionBar(MiniMessage.miniMessage().deserialize("<red>✘ Biometric mismatch!</red>"));
                        }
                    }
                }
            }
        }

        // Only evaluate block-step traps if player actually stepped into a different block
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        Block feet = event.getTo().getBlock();
        Block under = feet.getRelative(BlockFace.DOWN);
        checkStepTrap(player, feet);
        checkStepTrap(player, under);
    }

    private void checkStepTrap(Player player, Block b) {
        SecurityBlockData data = plugin.getBlockDataManager().getBlockData(b);
        if (data == null) return;

        boolean authorized = data.isAuthorized(player.getUniqueId());
        SecurityItemType type = data.getType();

        switch (type) {
            case LANDMINE, TRACK_MINE -> {
                if (authorized) return;
                b.setType(Material.AIR);
                plugin.getBlockDataManager().unregisterBlock(b);
                VersionCompat.spawnExplosionParticle(b.getWorld(), b.getLocation().add(0.5, 0.5, 0.5));
                b.getWorld().createExplosion(b.getLocation().add(0.5, 0.5, 0.5),
                        (float) plugin.getConfig().getDouble("landmines.explosion-power", 3.5),
                        false,
                        plugin.getConfig().getBoolean("landmines.damage-terrain", false));
            }
            case BOUNCING_BETTY -> {
                if (authorized) return;
                b.setType(Material.AIR);
                plugin.getBlockDataManager().unregisterBlock(b);
                b.getWorld().playSound(b.getLocation(), Sound.ENTITY_TNT_PRIMED, 1.0f, 1.6f);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    Location airLoc = b.getLocation().add(0.5, 1.6, 0.5);
                    VersionCompat.spawnExplosionParticle(b.getWorld(), airLoc);
                    b.getWorld().createExplosion(airLoc, 4.0f, false, false);
                }, 12L);
            }
            case CAGE_TRAP -> {
                if (authorized) return;
                b.setType(Material.AIR);
                plugin.getBlockDataManager().unregisterBlock(b);
                Location c = player.getLocation();
                for (int dy = 0; dy <= 2; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dy == 2 || Math.abs(dx) == 1 || Math.abs(dz) == 1) {
                                Block wall = c.getBlock().getRelative(dx, dy, dz);
                                if (wall.getType() == Material.AIR) {
                                    wall.setType(Material.IRON_BARS);
                                    plugin.getBlockDataManager().registerBlock(wall, SecurityItemType.REINFORCED_IRON_BARS,
                                            Bukkit.getOfflinePlayer(data.getOwnerUuid()).getPlayer() != null
                                                    ? Bukkit.getPlayer(data.getOwnerUuid()) : player);
                                }
                            }
                        }
                    }
                }
                player.playSound(c, Sound.BLOCK_ANVIL_LAND, 1.0f, 0.8f);
                player.sendMessage(MiniMessage.miniMessage().deserialize("<red>⚠ Trapped inside a SecurityCraft Cage Trap!</red>"));
            }
            case FAKE_WATER -> {
                if (!authorized) {
                    player.damage(3.0);
                    player.sendActionBar(MiniMessage.miniMessage().deserialize("<red>⚡ Shocked by Fake Water!</red>"));
                }
            }
            case FAKE_LAVA -> {
                if (authorized) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 1));
                } else {
                    player.setFireTicks(60);
                    player.damage(3.0);
                }
            }
            default -> {}
        }
    }

    @EventHandler
    public void onEntityInteract(EntityInteractEvent event) {
        Block block = event.getBlock();
        if (plugin.getBlockDataManager().isProtectedDoorBlock(block)
                || plugin.getBlockDataManager().isNearAnyProtectedDoor(block)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        if (!plugin.getBlockDataManager().isInCameraView(player)) return;

        long now = System.currentTimeMillis();
        if (now - cctvClickCooldown.getOrDefault(player.getUniqueId(), 0L) > 250L) {
            cctvClickCooldown.put(player.getUniqueId(), now);
            plugin.getBlockDataManager().cycleCameraView(player, 1);
        }
    }

    @EventHandler
    public void onHotbarScrollInCctv(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getBlockDataManager().isInCameraView(player)) return;

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        if (now - cctvClickCooldown.getOrDefault(player.getUniqueId(), 0L) > 180L) {
            cctvClickCooldown.put(player.getUniqueId(), now);
            int diff = event.getNewSlot() - event.getPreviousSlot();
            if (diff > 4) diff -= 9;
            else if (diff < -4) diff += 9;
            plugin.getBlockDataManager().cycleCameraView(player, diff >= 0 ? 1 : -1);
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (plugin.getBlockDataManager().isDecoyEntity(event.getRightClicked().getUniqueId())) {
            event.setCancelled(true);
        }
        Player player = event.getPlayer();
        if (plugin.getBlockDataManager().isInCameraView(player)) {
            event.setCancelled(true);
            long now = System.currentTimeMillis();
            if (now - cctvClickCooldown.getOrDefault(player.getUniqueId(), 0L) > 250L) {
                cctvClickCooldown.put(player.getUniqueId(), now);
                plugin.getBlockDataManager().cycleCameraView(player, -1);
            }
        }
    }

    @EventHandler
    public void onDecoyDamage(EntityDamageEvent event) {
        if (plugin.getBlockDataManager().isDecoyEntity(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDecoyManipulate(PlayerArmorStandManipulateEvent event) {
        if (plugin.getBlockDataManager().isDecoyEntity(event.getRightClicked().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSpectatorTeleport(PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE
                && plugin.getBlockDataManager().isInCameraView(event.getPlayer())) {
            var session = plugin.getBlockDataManager().getCameraSession(event.getPlayer());
            if (session != null && System.currentTimeMillis() < session.switchingUntilMs) {
                return;
            }
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onStopSpectating(com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getBlockDataManager().isInCameraView(player)) return;
        var session = plugin.getBlockDataManager().getCameraSession(player);
        if (session != null && System.currentTimeMillis() < session.switchingUntilMs) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && plugin.getBlockDataManager().isInCameraView(player)) {
                plugin.getBlockDataManager().exitCameraView(player);
            }
        });
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking() && plugin.getBlockDataManager().isInCameraView(event.getPlayer())) {
            plugin.getBlockDataManager().exitCameraView(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getBlockDataManager().isInCameraView(event.getPlayer())) {
            plugin.getBlockDataManager().exitCameraView(event.getPlayer());
        }
    }
}

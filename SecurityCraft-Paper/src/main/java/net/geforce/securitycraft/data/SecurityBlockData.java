package net.geforce.securitycraft.data;

import net.geforce.securitycraft.items.SecurityItemType;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent state for any placed SecurityCraft or reinforced block in the world.
 */
public class SecurityBlockData {

    private final String locationKey;
    private final String worldName;
    private final int x;
    private final int y;
    private final int z;
    private final SecurityItemType type;
    private UUID ownerUuid;
    private String ownerName;
    private String passcode; // null until configured, defaults to "1337" or first-set
    private int requiredLevel = 1;
    private boolean armed = true;
    private boolean toggleMode = false;
    private String signature;
    private String label;
    private float yaw = 0f;
    private float pitch = 15f;
    private static final DateTimeFormatter LOG_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Set<UUID> whitelist = new HashSet<>();
    private final Set<UUID> codeAuthorizedPlayers = new HashSet<>();
    private final List<String> linkedLocations = new ArrayList<>();
    private final List<String> accessLogs = new ArrayList<>();
    private final List<String> archivedLogs = new ArrayList<>();

    public SecurityBlockData(String locationKey, SecurityItemType type, UUID ownerUuid, String ownerName) {
        this.locationKey = locationKey;
        this.type = type;
        this.ownerUuid = ownerUuid;
        this.ownerName = ownerName;
        String parsedWorld = null;
        int px = 0, py = 0, pz = 0;
        if (locationKey != null) {
            String[] parts = locationKey.split(",");
            if (parts.length == 4) {
                try {
                    parsedWorld = parts[0];
                    px = Integer.parseInt(parts[1]);
                    py = Integer.parseInt(parts[2]);
                    pz = Integer.parseInt(parts[3]);
                } catch (NumberFormatException ignored) {
                    parsedWorld = null;
                }
            }
        }
        this.worldName = parsedWorld;
        this.x = px;
        this.y = py;
        this.z = pz;
    }

    public String getLocationKey() {
        return locationKey;
    }

    public String getWorldName() {
        return worldName;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public boolean isBaseProtectionAnchor() {
        return type == SecurityItemType.KEYPAD
                || type == SecurityItemType.KEYCARD_READER
                || type == SecurityItemType.RETINAL_SCANNER
                || type == SecurityItemType.REINFORCED_DOOR
                || type == SecurityItemType.REINFORCED_TRAPDOOR
                || type == SecurityItemType.CCTV_MONITOR;
    }

    public boolean isWithinRadius(org.bukkit.block.Block block, int radius) {
        if (block == null || radius <= 0 || worldName == null) return false;
        if (!worldName.equals(block.getWorld().getName())) return false;
        return Math.abs(block.getX() - x) <= radius
                && Math.abs(block.getY() - y) <= radius
                && Math.abs(block.getZ() - z) <= radius;
    }

    public SecurityItemType getType() {
        return type;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getPasscode() {
        return passcode;
    }

    public void setPasscode(String passcode) {
        this.passcode = passcode;
    }

    public int getRequiredLevel() {
        return requiredLevel;
    }

    public void setRequiredLevel(int requiredLevel) {
        this.requiredLevel = Math.max(1, Math.min(5, requiredLevel));
    }

    public boolean isArmed() {
        return armed;
    }

    public void setArmed(boolean armed) {
        this.armed = armed;
    }

    public boolean isToggleMode() {
        return toggleMode;
    }

    public void setToggleMode(boolean toggleMode) {
        this.toggleMode = toggleMode;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getOrCreateSignature() {
        if (signature == null || signature.isEmpty()) {
            signature = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        }
        return signature;
    }

    public String regenerateSignature() {
        this.signature = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        return this.signature;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public float getYaw() {
        return yaw;
    }

    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    public float getPitch() {
        return pitch;
    }

    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    public Set<UUID> getWhitelist() {
        return whitelist;
    }

    public Set<UUID> getCodeAuthorizedPlayers() {
        return codeAuthorizedPlayers;
    }

    public boolean isCodeAuthorized(UUID playerUuid) {
        return playerUuid != null && codeAuthorizedPlayers.contains(playerUuid);
    }

    public void authorizeCodePlayer(UUID playerUuid) {
        if (playerUuid != null) {
            codeAuthorizedPlayers.add(playerUuid);
        }
    }

    public void clearCodeAuthorizations() {
        codeAuthorizedPlayers.clear();
    }

    public List<String> getLinkedLocations() {
        return linkedLocations;
    }

    public List<String> getAccessLogs() {
        return accessLogs;
    }

    public List<String> getArchivedLogs() {
        return archivedLogs;
    }

    public boolean isAuthorized(UUID playerUuid) {
        if (playerUuid == null) return false;
        return playerUuid.equals(ownerUuid) || whitelist.contains(playerUuid);
    }

    public void addLog(String entry) {
        accessLogs.add(0, entry);
    }

    /**
     * Moves aged logs (older than `archiveAfterHours`) and overflow logs (beyond `maxActive`)
     * into `archivedLogs` without ever deleting or clearing history.
     */
    public boolean archiveLogsIfNeeded(int maxActive, int archiveAfterHours) {
        boolean changed = false;
        List<String> newlyArchived = new ArrayList<>();

        if (archiveAfterHours > 0 && !accessLogs.isEmpty()) {
            LocalDateTime cutoff = LocalDateTime.now().minusHours(archiveAfterHours);
            var it = accessLogs.iterator();
            while (it.hasNext()) {
                String entry = it.next();
                int idx = entry.lastIndexOf(" @ ");
                if (idx >= 0) {
                    String ts = entry.substring(idx + 3).trim();
                    if (ts.length() == 19) {
                        try {
                            LocalDateTime loggedAt = LocalDateTime.parse(ts, LOG_TIME_FMT);
                            if (loggedAt.isBefore(cutoff)) {
                                newlyArchived.add(entry);
                                it.remove();
                                changed = true;
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
        }

        if (maxActive > 0 && accessLogs.size() > maxActive) {
            List<String> overflow = new ArrayList<>(accessLogs.subList(maxActive, accessLogs.size()));
            accessLogs.subList(maxActive, accessLogs.size()).clear();
            newlyArchived.addAll(overflow);
            changed = true;
        }

        if (!newlyArchived.isEmpty()) {
            archivedLogs.addAll(0, newlyArchived);
        }
        return changed;
    }
}

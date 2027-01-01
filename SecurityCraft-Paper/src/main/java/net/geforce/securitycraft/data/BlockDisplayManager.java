package net.geforce.securitycraft.data;

import net.geforce.securitycraft.SecurityCraftPaper;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Purges any legacy 3D ItemDisplay block overlay entities from worlds/chunks.
 * Placed SecurityCraft blocks now use direct resource-pack block textures
 * (Java/ViaVersion + Bedrock) with zero overlay entities spawned on top.
 */
public class BlockDisplayManager implements Listener {

    private final NamespacedKey displayKey;

    public BlockDisplayManager(SecurityCraftPaper plugin) {
        this.displayKey = new NamespacedKey(plugin, "sc_display_block");
    }

    public void initializeAllLoadedDisplays() {
        removeAllDisplays();
    }

    public void syncBlockDisplay(Block block, SecurityBlockData data) {
        // Direct block textures are handled cleanly by the Crossplay Resource Packs.
        // No 3D overlay entities are spawned on top of placed blocks.
    }

    public void removeBlockDisplay(Block block) {
        // Nothing to remove when 3D overlays are disabled.
    }

    public void removeAllDisplays() {
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntitiesByClass(ItemDisplay.class)) {
                if (e.getPersistentDataContainer().has(displayKey, PersistentDataType.STRING)) {
                    e.remove();
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChunkLoad(ChunkLoadEvent event) {
        purgeOrphanDisplays(event.getChunk());
    }

    private void purgeOrphanDisplays(Chunk chunk) {
        for (Entity e : chunk.getEntities()) {
            if (e instanceof ItemDisplay && e.getPersistentDataContainer().has(displayKey, PersistentDataType.STRING)) {
                e.remove();
            }
        }
    }
}

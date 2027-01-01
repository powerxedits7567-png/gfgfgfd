package net.geforce.securitycraft.geyser;

import net.geforce.securitycraft.items.SecurityItemType;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/**
 * Pure Bukkit/Java abstraction for Bedrock crossplay UIs.
 * Allows SecurityCraftPaper to run cleanly even if Geyser-Spigot is not installed!
 */
public interface BedrockBridge {

    boolean isBedrockPlayer(Player player);

    void openKeypadForm(Player player, Block keypadBlock);

    void openPinSetupForm(Player player, Block targetBlock);

    void openCatalogForm(Player player);

    void openRecipeForm(Player player, SecurityItemType type);

    void openKeycardConfigForm(Player player, Block readerBlock);

    void openUsernameLoggerForm(Player player, Block loggerBlock);

    void openUsernameLoggerForm(Player player, Block loggerBlock, boolean archiveView, int page);

    void openCameraMonitorForm(Player player);

    void openMineRemoteForm(Player player);
}

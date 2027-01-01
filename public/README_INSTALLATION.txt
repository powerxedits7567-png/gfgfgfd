======================================================================
  SECURITYCRAFT FOR PAPERMC (JAVA, VIAVERSION, MODDED & BEDROCK)
======================================================================

1. PLUGIN INSTALLATION:
   - Drop SecurityCraft-Paper-2.0.0-CROSSPLAY.jar into your server's plugins/ folder.
   - Restart PaperMC (1.20.4 - 1.21.5+ / 26.x).
   - Supports Vanilla Java, ViaVersion (1.8-26.x), Modded (Forge/Fabric/JEI),
     and Bedrock NetherNet (GeyserMC + Floodgate) purely server-side!

2. SENTRY TURRET (6-WAY DIRECTIONAL PLACEMENT):
   - Place the Automated Sentry Turret on floors, walls, or ceilings in any direction
     (North, South, East, West, Up, or Down).
   - Right-click the placed turret anytime to rotate/aim it!

3. FORGE-STYLE CROSSPLAY RESOURCE PACKS (BLOCKS & ITEMS):
   - Directly replaces placed block textures AND inventory item icons
     (Sentry Turrets, Keypads, Reinforced Doors & Trapdoors, Keycard Readers,
     Retinal Scanners, Mines, Lasers, Cameras, CCTV Desk, etc.) — no 3D overlays!
   - BEDROCK (GeyserMC): Applied AUTOMATICALLY! On startup, SecurityCraftPaper
     auto-installs SecurityCraft-Bedrock-Pack.mcpack & custom_mappings into
     plugins/Geyser-Spigot/ (placed block textures + custom item icons).
   - JAVA & VIAVERSION (1.14 - 26.x): Does NOT auto-apply unless configured:
     * Option A (Client): Download SecurityCraft-Java-ViaVer-Pack.zip and
       enable it in Options -> Resource Packs.
     * Option B (Auto-Push Server-Wide): Host SecurityCraft-Java-ViaVer-Pack.zip
       on a direct HTTPS URL, then set resource-pack.enabled: true and
       resource-pack.url in plugins/SecurityCraftPaper/config.yml so Java
       players receive it automatically on join!
   - Run /sc pack in-game to verify pack sync status.

import fs from 'fs';
import path from 'path';

const projectDir = path.resolve(process.cwd(), 'SecurityCraft-Paper');
const targetFile = path.resolve(process.cwd(), 'src/data/sourceCodeFiles.ts');

const filesMeta = [
  { path: 'pom.xml', language: 'xml', category: 'build', description: 'Maven configuration for PaperMC 1.20/1.21/26.x, GeyserMC API, and Cumulus API' },
  { path: 'src/main/resources/plugin.yml', language: 'yaml', category: 'config', description: 'PaperMC plugin manifest with /sc, /givekeycard, and GeyserMC/Floodgate softdepend' },
  { path: 'src/main/resources/config.yml', language: 'yaml', category: 'config', description: 'Main plugin settings for redstone delays, laser distances, and Geyser Bedrock forms' },
  { path: 'src/main/resources/messages.yml', language: 'yaml', category: 'config', description: 'Customizable MiniMessage & Bedrock-friendly chat notifications' },
  { path: 'src/main/java/net/geforce/securitycraft/SecurityCraftPaper.java', language: 'java', category: 'core', description: 'Main PlugMan-safe plugin class: initializes recipes, persistence, Geyser bridge, listeners, and tasks' },
  { path: 'src/main/java/net/geforce/securitycraft/items/SecurityItemType.java', language: 'java', category: 'core', description: 'Enum catalog of all 45 SecurityCraft blocks, mines, reinforced structures, keycards, and gadgets' },
  { path: 'src/main/java/net/geforce/securitycraft/items/SecurityItemFactory.java', language: 'java', category: 'core', description: 'Builds custom NBT/PDC items and registers all 45 crafting recipes cleanly on enable/reload' },
  { path: 'src/main/java/net/geforce/securitycraft/data/SecurityBlockData.java', language: 'java', category: 'core', description: 'Persistent POJO storing owner UUID, PIN passcode, whitelist, clearance level, and visitor logs' },
  { path: 'src/main/java/net/geforce/securitycraft/data/BlockDataManager.java', language: 'java', category: 'core', description: 'YAML-backed persistence (blocks.yml), laser linking, redstone/door pulsing, and camera sessions' },
  { path: 'src/main/java/net/geforce/securitycraft/data/BlockDisplayManager.java', language: 'java', category: 'core', description: 'Legacy 3D ItemDisplay overlay cleanup (placed blocks use direct resource-pack textures)' },
  { path: 'src/main/java/net/geforce/securitycraft/gui/SecurityMenuGui.java', language: 'java', category: 'core', description: 'Unified Java Chest GUIs (Catalog, Keypad, Keycard Config, Logger, Camera Monitor, MRAT)' },
  { path: 'src/main/java/net/geforce/securitycraft/geyser/BedrockBridge.java', language: 'java', category: 'geyser', description: 'Geyser-decoupled interface so standalone Paper servers never hit NoClassDefFoundError' },
  { path: 'src/main/java/net/geforce/securitycraft/geyser/GeyserFormHook.java', language: 'java', category: 'geyser', description: 'Native Bedrock Cumulus Modal Forms (Catalog, Keypad, Pin Setup, Camera Monitor, MRAT)' },
  { path: 'src/main/java/net/geforce/securitycraft/listeners/BlockLifecycleListener.java', language: 'java', category: 'listeners', description: 'Handles block placement, ownership, Universal Block Remover, TNT/Creeper/Wither & Piston immunity' },
  { path: 'src/main/java/net/geforce/securitycraft/listeners/SecurityInteractListener.java', language: 'java', category: 'listeners', description: 'Handles right-click interactions for all blocks, gadgets (Taser, Codebreaker, Reinforcer), and GUIs' },
  { path: 'src/main/java/net/geforce/securitycraft/listeners/TrapAndSensorListener.java', language: 'java', category: 'listeners', description: 'Handles Retinal Scanner raytracing, Landmines, Bouncing Betty, Cage Trap, Fake Water/Lava, and Camera view' },
  { path: 'src/main/java/net/geforce/securitycraft/listeners/PlayerInventoryListener.java', language: 'java', category: 'listeners', description: 'Unlocks all 45 recipes in the real Recipe Book on join, gives first-join Manual, and supports Creative Pick-Block' },
  { path: 'src/main/java/net/geforce/securitycraft/tasks/SecurityTickTask.java', language: 'java', category: 'listeners', description: '10Hz tick loop for Laser Beams, Alarms, Sentry Turrets, I.M.S., Trophy System, Claymores, and Scanners' },
  { path: 'src/main/java/net/geforce/securitycraft/commands/SecurityCraftCommand.java', language: 'java', category: 'core', description: 'Command & TabCompleter for /sc (/sc menu, /sc give <item|all>, /sc book, /sc whitelist, /sc bypass)' },
  { path: 'src/main/java/net/geforce/securitycraft/commands/GiveKeycardCommand.java', language: 'java', category: 'core', description: 'Command & TabCompleter for /givekeycard <player> <1-5>' },
  { path: 'src/main/java/net/geforce/securitycraft/compat/ClientCompatManager.java', language: 'java', category: 'core', description: 'ViaVersion/ViaBackwards/ViaRewind protocol bridge, Modded Forge/Fabric client detection, and Bedrock NetherNet status' },
  { path: 'src/main/java/net/geforce/securitycraft/util/VersionCompat.java', language: 'java', category: 'core', description: 'Cross-version Paper API compatibility helper (1.20.x, 1.21.x, 26.x+)' },
  { path: 'README.md', language: 'markdown', category: 'build', description: 'Setup guide for PaperMC + GeyserMC NetherNet + ViaVersion + Modded clients' }
];

const entries = filesMeta.map(m => {
  const full = path.join(projectDir, m.path);
  const content = fs.readFileSync(full, 'utf-8');
  return {
    path: m.path,
    filename: path.basename(m.path),
    language: m.language,
    category: m.category,
    description: m.description,
    content
  };
});

const out = `import { SourceFile } from '../types/securitycraft';

export const SOURCE_FILES: SourceFile[] = ${JSON.stringify(entries, null, 2)};
`;

fs.writeFileSync(targetFile, out, 'utf-8');
console.log('Synced', entries.length, 'source files into src/data/sourceCodeFiles.ts');

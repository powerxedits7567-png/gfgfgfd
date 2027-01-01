import { SecurityBlock } from '../types/securitycraft';

export const SECURITY_BLOCKS: SecurityBlock[] = [
  {
    id: 'keypad',
    type: 'keypad',
    name: 'Keypad (PIN Passcode)',
    category: 'Access Control',
    icon: 'KeyRound',
    forgeOriginalName: 'securitycraft:keypad',
    paperImplementation: 'Polished Blackstone Button tracked in blocks.yml. Prompts owner for 4-8 digit PIN on placement, opens interactive Chest PIN GUI on Java, and triggers redstone + adjacent Iron Doors.',
    bedrockSupport: 'Uses Geyser Cumulus CustomForm modal dialogue. Mobile touch & console players get a native onscreen number prompt instead of chest slots.',
    description: 'Wall-mounted electronic security keypad. Emits a configurable redstone pulse or toggles adjacent Iron Doors when the correct numeric PIN is submitted.',
    defaultConfig: {
      pin: '1337',
      pulseTicks: 60,
      maxAttempts: 5,
      lockoutSeconds: 30,
      toggleMode: false
    }
  },
  {
    id: 'laser_block',
    type: 'laser_block',
    name: 'Laser Block & Beam Tripwire',
    category: 'Perimeter Defense',
    icon: 'Activity',
    forgeOriginalName: 'securitycraft:laser_block',
    paperImplementation: 'Auto-links aligned Laser Blocks up to 25 blocks apart on X/Y/Z. Draws cross-version Dust/Redstone beams via SecurityTickTask and zaps unauthorized players.',
    bedrockSupport: 'Particles are translated by Geyser into vanilla Bedrock particles (minecraft:redstone_wire_dust_particle). Fully visible on both clients.',
    description: 'Forms an active laser security tripwire between two aligned blocks. Any unauthorized player crossing the beam triggers alarms and redstone.',
    defaultConfig: {
      maxDistance: 25,
      damageOnBreach: 4.0,
      alarmSound: true,
      laserColor: '#ef4444',
      activeStatus: true
    }
  },
  {
    id: 'retinal_scanner',
    type: 'retinal_scanner',
    name: 'Retinal Scanner (Biometric)',
    category: 'Access Control',
    icon: 'ScanEye',
    forgeOriginalName: 'securitycraft:retinal_scanner',
    paperImplementation: 'PlayerMoveEvent raytracing checking if the player is within 4 blocks and looking directly into the scanner block center. Pulses redstone & opens adjacent Iron Doors.',
    bedrockSupport: 'Bedrock player head rotation & look vectors are translated seamlessly via Geyser NetherNet WebRTC packets. No client mod required.',
    description: 'High-tech biometric scanner. Reads player facial identity and UUID. Instantly pulses redstone when the owner or whitelisted player looks into it.',
    defaultConfig: {
      scanDistance: 4,
      requireDirectLook: true,
      ownerUUID: 'Player_Alex',
      redstoneDelay: 60
    }
  },
  {
    id: 'keycard_reader',
    type: 'keycard_reader',
    name: 'Keycard Reader & Cards (Lv 1-5)',
    category: 'Access Control',
    icon: 'CreditCard',
    forgeOriginalName: 'securitycraft:keycard_reader',
    paperImplementation: 'Right-click verification checking PersistentDataContainer item tags on Keycards (Lv 1-5). Shift+Right-Click as owner opens level selector GUI.',
    bedrockSupport: 'Geyser CustomForm slider lets owners configure required clearance level (1-5) natively on Bedrock.',
    description: 'Reads encrypted keycards from Level 1 (Guest) to Level 5 (Facility Administrator). Allows or denies entry based on clearance.',
    defaultConfig: {
      requiredLevel: 3,
      currentCardLevel: 3,
      swipeMode: 'HOLD_AND_CLICK'
    }
  },
  {
    id: 'reinforced_door',
    type: 'reinforced_door',
    name: 'Reinforced Iron Door & Trapdoor',
    category: 'Reinforcement',
    icon: 'DoorClosed',
    forgeOriginalName: 'securitycraft:reinforced_iron_door',
    paperImplementation: 'Tracks both door halves in blocks.yml. Detects Keypads directly adjacent OR mounted on the doorframe wall block. Persists per-player code unlocks (unlockedPlayers) so only players who entered the right PIN can open/use the door, while blocking buttons & pressure plates.',
    bedrockSupport: 'Bedrock players enter the PIN via native Cumulus form; once verified, that player can open/close Iron & Reinforced Doors directly while others without the code remain locked out.',
    description: 'Heavy reinforced & keypad-locked security door immune to buttons, pressure plates, levers, hand opening, zombies, TNT, and mining. Requires valid Keypad PIN, Keycard, or Retinal scan.',
    defaultConfig: {
      blastImmune: true,
      villagerProof: true,
      isOpen: false
    }
  },
  {
    id: 'reinforced_block',
    type: 'reinforced_block',
    name: 'Reinforced Blocks (Stone / Obsidian / Glass)',
    category: 'Reinforcement',
    icon: 'Shield',
    forgeOriginalName: 'securitycraft:reinforced_obsidian',
    paperImplementation: 'EntityExplodeEvent, BlockExplodeEvent, PistonExtend/Retract & BlockBreakEvent filter. Also includes Universal Block Reinforcer to reinforce any vanilla block.',
    bedrockSupport: 'Server-side explosion & mining prevention works identically for Bedrock players; blocks will not vanish or drop items during explosions.',
    description: 'Extreme protection building blocks (Stone, Obsidian, Deepslate, Glass, Iron Bars) that withstand TNT blasts, Withers, Pistons, and unauthorized pickaxes.',
    defaultConfig: {
      explosionResistance: 10000,
      pistonPushable: false,
      blockType: 'Reinforced Deepslate'
    }
  },
  {
    id: 'landmine',
    type: 'landmine',
    name: 'Landmine, Bouncing Betty & Claymore',
    category: 'Perimeter Defense',
    icon: 'Bomb',
    forgeOriginalName: 'securitycraft:landmine',
    paperImplementation: 'Includes Landmine, Bouncing Betty (air-burst), Claymore, Track Mine, Chest/Furnace Mines, and I.M.S. All defusable with Wire Cutters and controllable via MRAT.',
    bedrockSupport: 'Bedrock players stepping on mines trigger instantaneous server explosions. Defusal & remote access work via touch & Cumulus forms.',
    description: 'Concealed explosive devices & automated I.M.S. launchers. Detonates when triggered by unauthorized trespassers; safely disarmed with Wire Cutters.',
    defaultConfig: {
      armed: true,
      explosionPower: 3.5,
      terrainDamage: false,
      isDefused: false
    }
  },
  {
    id: 'alarm',
    type: 'alarm',
    name: 'CCTV System, Camera Desk & Alarms',
    category: 'Surveillance',
    icon: 'BellRing',
    forgeOriginalName: 'securitycraft:alarm',
    paperImplementation: 'Full persistent CCTV network: auto-linked Security Cameras, CCTV Control Desk + Monitor GUI, /sc camname labels, Night Vision (/sc camnv), Left/Right-Click live feed cycling, Sentry Turrets, Trophy System & Alarms.',
    bedrockSupport: 'Opens native Geyser Cumulus CCTV Control Room form listing all named cameras, plus ActionBar HUD & touch-friendly camera switching.',
    description: 'Persistent multi-camera CCTV network (with Night Vision, custom labels & Left/Right-Click cycling), automated Sentry Turrets, Trophy interceptors, and Alarms.',
    defaultConfig: {
      sirenActive: false,
      flashingLamp: true,
      pitchLevel: 1.8,
      soundVolume: 100
    }
  }
];

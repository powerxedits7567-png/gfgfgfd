package net.geforce.securitycraft.items;

import org.bukkit.Material;

/**
 * Complete catalog of Geforce132's SecurityCraft blocks, mines, reinforced structures,
 * surveillance hardware, and tools adapted natively for PaperMC (Java & Bedrock).
 */
public enum SecurityItemType {

    // === ACCESS CONTROL & LOCKS ===
    KEYPAD(
            "keypad", "Security Keypad", Category.ACCESS_CONTROL,
            Material.POLISHED_BLACKSTONE_BUTTON, 1001, true,
            "PIN-protected electronic keypad. Emits redstone & opens adjacent iron doors."
    ),
    KEYCARD_READER(
            "keycard_reader", "Keycard Reader", Category.ACCESS_CONTROL,
            Material.CHISELED_POLISHED_BLACKSTONE, 1002, true,
            "Reads Security Keycards (Levels 1-5). Shift+Right-Click as owner to set level."
    ),
    RETINAL_SCANNER(
            "retinal_scanner", "Retinal Scanner", Category.ACCESS_CONTROL,
            Material.OBSERVER, 1003, true,
            "Biometric eye scanner. Looks at owner/whitelisted player to pulse redstone."
    ),
    PASSWORD_CHEST(
            "password_chest", "Password-Protected Chest", Category.ACCESS_CONTROL,
            Material.TRAPPED_CHEST, 1004, true,
            "Blast-proof storage chest secured with a 4-8 digit passcode."
    ),
    PASSWORD_FURNACE(
            "password_furnace", "Password-Protected Furnace", Category.ACCESS_CONTROL,
            Material.BLAST_FURNACE, 1005, true,
            "Blast-proof furnace secured with a 4-8 digit passcode."
    ),
    USERNAME_LOGGER(
            "username_logger", "Username Logger", Category.ACCESS_CONTROL,
            Material.LECTERN, 1006, true,
            "Logs all players passing within 5 blocks. Right-click to inspect log."
    ),
    INVENTORY_SCANNER(
            "inventory_scanner", "Inventory Scanner", Category.ACCESS_CONTROL,
            Material.DROPPER, 1007, true,
            "Scans nearby players for contraband (TNT/Weapons) and triggers alarm."
    ),

    // === SURVEILLANCE & PERIMETER DEFENSE ===
    LASER_BLOCK(
            "laser_block", "Laser Block", Category.DEFENSE,
            Material.REDSTONE_LAMP, 1010, true,
            "Place 2 aligned Laser Blocks (up to 25 blocks) to form a lethal tripwire beam."
    ),
    SECURITY_CAMERA(
            "security_camera", "Security Camera", Category.DEFENSE,
            Material.DISPENSER, 1011, true,
            "Live surveillance camera. Auto-links to your CCTV Control Desk & Camera Monitor."
    ),
    CCTV_MONITOR(
            "cctv_monitor", "CCTV Control Desk", Category.DEFENSE,
            Material.CARTOGRAPHY_TABLE, 1018, true,
            "Surveillance station! Right-click to view & cycle all CCTV Security Cameras with Night Vision."
    ),
    ALARM(
            "alarm", "Security Alarm", Category.DEFENSE,
            Material.BELL, 1012, true,
            "Emits loud emergency siren and alerts when powered by redstone or lasers."
    ),
    SENTRY(
            "sentry", "Automated Sentry Turret", Category.DEFENSE,
            Material.PISTON, 1013, true,
            "Places in any direction (floor, wall, ceiling). Right-click to aim; shoots mobs & intruders within 12 blocks."
    ),
    TROPHY_SYSTEM(
            "trophy_system", "Trophy System", Category.DEFENSE,
            Material.LODESTONE, 1014, true,
            "Intercepts and destroys incoming arrows, fireballs, and TNT projectiles."
    ),
    CAGE_TRAP(
            "cage_trap", "Cage Trap", Category.DEFENSE,
            Material.IRON_BARS, 1015, true,
            "Snaps a reinforced Iron Bar cage around any intruder who steps on it."
    ),
    FAKE_WATER(
            "fake_water", "Harming Fake Water", Category.DEFENSE,
            Material.LIGHT_BLUE_TERRACOTTA, 1016, true,
            "Disguised trap block that shocks unauthorized players who touch it."
    ),
    FAKE_LAVA(
            "fake_lava", "Healing Fake Lava", Category.DEFENSE,
            Material.ORANGE_TERRACOTTA, 1017, true,
            "Disguised trap block that regenerates the owner but burns intruders."
    ),

    // === MINES & EXPLOSIVES ===
    LANDMINE(
            "landmine", "Landmine", Category.MINES,
            Material.HEAVY_WEIGHTED_PRESSURE_PLATE, 1020, true,
            "Explodes when stepped on by non-owners. Defuse with Wire Cutters."
    ),
    BOUNCING_BETTY(
            "bouncing_betty", "Bouncing Betty", Category.MINES,
            Material.LIGHT_WEIGHTED_PRESSURE_PLATE, 1021, true,
            "Launches upward with a fuse hiss before detonating in mid-air."
    ),
    CLAYMORE(
            "claymore", "Claymore Mine", Category.MINES,
            Material.TRIPWIRE_HOOK, 1022, true,
            "Directional proximity mine. Detonates when intruders walk near it."
    ),
    TRACK_MINE(
            "track_mine", "Track Mine", Category.MINES,
            Material.DETECTOR_RAIL, 1023, true,
            "Explosive rail that detonates when unauthorized players ride over it."
    ),
    CHEST_MINE(
            "chest_mine", "Trap Chest Mine", Category.MINES,
            Material.CHEST, 1024, true,
            "Looks like a normal chest—explodes instantly if an intruder opens it!"
    ),
    FURNACE_MINE(
            "furnace_mine", "Trap Furnace Mine", Category.MINES,
            Material.FURNACE, 1025, true,
            "Looks like a normal furnace—explodes instantly if an intruder opens it!"
    ),
    IMS(
            "ims", "I.M.S. (Intelligent Munitions)", Category.MINES,
            Material.OBSIDIAN, 1026, true,
            "Fires up to 4 homing explosive charges at nearby intruders & monsters."
    ),

    // === REINFORCED BLOCKS & DOORS ===
    REINFORCED_DOOR(
            "reinforced_door", "Reinforced Iron Door", Category.REINFORCED,
            Material.IRON_DOOR, 1030, true,
            "Unbreakable door controlled only by Keypads, Keycards, and Scanners."
    ),
    REINFORCED_TRAPDOOR(
            "reinforced_trapdoor", "Reinforced Iron Trapdoor", Category.REINFORCED,
            Material.IRON_TRAPDOOR, 1031, true,
            "Unbreakable, blast-proof iron trapdoor."
    ),
    REINFORCED_STONE(
            "reinforced_stone", "Reinforced Stone", Category.REINFORCED,
            Material.STONE_BRICKS, 1032, true,
            "100% immune to TNT, Creepers, Withers, Pistons, and non-owner pickaxes."
    ),
    REINFORCED_OBSIDIAN(
            "reinforced_obsidian", "Reinforced Obsidian", Category.REINFORCED,
            Material.CRYING_OBSIDIAN, 1033, true,
            "Vault-grade reinforced obsidian immune to all explosives & Withers."
    ),
    REINFORCED_DEEPSLATE(
            "reinforced_deepslate", "Reinforced Deepslate", Category.REINFORCED,
            Material.REINFORCED_DEEPSLATE, 1034, true,
            "Indestructible bunker deepslate owned exclusively by you."
    ),
    REINFORCED_GLASS(
            "reinforced_glass", "Reinforced Glass", Category.REINFORCED,
            Material.TINTED_GLASS, 1035, true,
            "Blast-proof armored security glass."
    ),
    REINFORCED_IRON_BARS(
            "reinforced_iron_bars", "Reinforced Iron Bars", Category.REINFORCED,
            Material.IRON_BARS, 1036, true,
            "Unbreakable jail/perimeter bars immune to TNT."
    ),

    // === TOOLS, KEYCARDS & GADGETS ===
    KEYCARD_LV1(
            "keycard_1", "Keycard (Level 1)", Category.TOOLS,
            Material.PAPER, 1041, false,
            "Level 1 Guest Clearance Keycard for Keycard Readers."
    ),
    KEYCARD_LV2(
            "keycard_2", "Keycard (Level 2)", Category.TOOLS,
            Material.PAPER, 1042, false,
            "Level 2 Staff Clearance Keycard for Keycard Readers."
    ),
    KEYCARD_LV3(
            "keycard_3", "Keycard (Level 3)", Category.TOOLS,
            Material.PAPER, 1043, false,
            "Level 3 Security Clearance Keycard for Keycard Readers."
    ),
    KEYCARD_LV4(
            "keycard_4", "Keycard (Level 4)", Category.TOOLS,
            Material.PAPER, 1044, false,
            "Level 4 Director Clearance Keycard for Keycard Readers."
    ),
    KEYCARD_LV5(
            "keycard_5", "Keycard (Level 5)", Category.TOOLS,
            Material.PAPER, 1045, false,
            "Level 5 Administrator Master Keycard (unlocks all levels)."
    ),
    UNIVERSAL_BLOCK_REMOVER(
            "remover", "Universal Block Remover", Category.TOOLS,
            Material.SHEARS, 1050, false,
            "OP & Staff (LuckPerms) only! Right-click or Left-click any security block, door, or protected block to remove."
    ),
    UNIVERSAL_BLOCK_REINFORCER(
            "reinforcer", "Universal Block Reinforcer", Category.TOOLS,
            Material.IRON_AXE, 1051, false,
            "Right-click ANY normal block in the world to make it reinforced & blast-proof!"
    ),
    UNIVERSAL_KEY_CHANGER(
            "key_changer", "Universal Key Changer", Category.TOOLS,
            Material.NAME_TAG, 1052, false,
            "Owners & OP Admins: Right-click any PIN-locked Door, Keypad, Chest, or Furnace to change its PIN."
    ),
    CODEBREAKER(
            "codebreaker", "Codebreaker", Category.TOOLS,
            Material.COMPARATOR, 1053, false,
            "Hacking tool! Right-click a locked Keypad or Chest for a chance to crack it."
    ),
    WIRE_CUTTERS(
            "wire_cutters", "Wire Cutters", Category.TOOLS,
            Material.SHEARS, 1054, false,
            "Right-click armed Landmines, Bouncing Betties, or Claymores to disarm them."
    ),
    CAMERA_MONITOR(
            "camera_monitor", "Camera Monitor", Category.TOOLS,
            Material.SPYGLASS, 1055, false,
            "Right-click a Security Camera to link it; right-click air to open Camera Feed."
    ),
    MINE_REMOTE_ACCESS_TOOL(
            "mrat", "Mine Remote Access Tool", Category.TOOLS,
            Material.RECOVERY_COMPASS, 1056, false,
            "Shift+Right-Click a mine to bind it; right-click air to remotely detonate/disarm."
    ),
    PORTABLE_RADAR(
            "portable_radar", "Portable Radar", Category.TOOLS,
            Material.CLOCK, 1057, false,
            "Right-click to scan for nearby players within 24 blocks."
    ),
    TASER(
            "taser", "Taser", Category.TOOLS,
            Material.BLAZE_ROD, 1058, false,
            "Right-click to fire a high-voltage stun shock at nearby intruders/mobs."
    ),
    SECURITYCRAFT_MANUAL(
            "manual", "SecurityCraft Manual", Category.TOOLS,
            Material.WRITTEN_BOOK, 1059, false,
            "Right-click to open the interactive SecurityCraft Blocks & Gadgets Catalog."
    );

    public enum Category {
        ACCESS_CONTROL("Access Control"),
        DEFENSE("Defense & Surveillance"),
        MINES("Mines & Traps"),
        REINFORCED("Reinforced Blocks"),
        TOOLS("Tools & Keycards");

        private final String displayName;

        Category(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final String id;
    private final String displayName;
    private final Category category;
    private final Material material;
    private final int customModelData;
    private final boolean placeableBlock;
    private final String description;

    SecurityItemType(String id, String displayName, Category category, Material material,
                     int customModelData, boolean placeableBlock, String description) {
        this.id = id;
        this.displayName = displayName;
        this.category = category;
        this.material = material;
        this.customModelData = customModelData;
        this.placeableBlock = placeableBlock;
        this.description = description;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Category getCategory() {
        return category;
    }

    public Material getMaterial() {
        return material;
    }

    public int getCustomModelData() {
        return customModelData;
    }

    public boolean isPlaceableBlock() {
        return placeableBlock;
    }

    public String getDescription() {
        return description;
    }

    public boolean isMine() {
        return category == Category.MINES;
    }

    public boolean isPasswordProtected() {
        return this == KEYPAD || this == PASSWORD_CHEST || this == PASSWORD_FURNACE;
    }

    public int getKeycardLevel() {
        return switch (this) {
            case KEYCARD_LV1 -> 1;
            case KEYCARD_LV2 -> 2;
            case KEYCARD_LV3 -> 3;
            case KEYCARD_LV4 -> 4;
            case KEYCARD_LV5 -> 5;
            default -> 0;
        };
    }

    public static SecurityItemType fromId(String id) {
        if (id == null) return null;
        String norm = id.trim().toLowerCase();
        // Friendly aliases
        switch (norm) {
            case "scanner", "retinal" -> { return RETINAL_SCANNER; }
            case "laser" -> { return LASER_BLOCK; }
            case "mine" -> { return LANDMINE; }
            case "keycard" -> { return KEYCARD_LV1; }
            case "camera" -> { return SECURITY_CAMERA; }
            case "cctv", "monitor" -> { return CCTV_MONITOR; }
            case "door" -> { return REINFORCED_DOOR; }
            case "chest" -> { return PASSWORD_CHEST; }
            case "furnace" -> { return PASSWORD_FURNACE; }
            case "turret" -> { return SENTRY; }
            case "book" -> { return SECURITYCRAFT_MANUAL; }
            case "keychanger", "pinchanger" -> { return UNIVERSAL_KEY_CHANGER; }
        }
        for (SecurityItemType t : values()) {
            if (t.id.equalsIgnoreCase(norm) || t.name().equalsIgnoreCase(norm)) {
                return t;
            }
        }
        return null;
    }
}

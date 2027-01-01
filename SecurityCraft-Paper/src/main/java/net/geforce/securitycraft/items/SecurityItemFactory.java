package net.geforce.securitycraft.items;

import net.geforce.securitycraft.SecurityCraftPaper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Builds SecurityCraft ItemStacks with PersistentDataContainer tags and registers
 * categorized crafting recipes for ALL 45 SecurityCraft items so every recipe appears
 * in players' real Inventory Recipe Books and in the interactive /sc Recipe Viewer.
 */
public class SecurityItemFactory {

    public static class RecipeDefinition {
        public final boolean shaped;
        public final int resultAmount;
        public final String[] shape;
        public final Map<Character, Material> ingredientMap;
        public final List<Material> shapelessIngredients;

        public RecipeDefinition(boolean shaped, int resultAmount, String[] shape,
                                Map<Character, Material> ingredientMap, List<Material> shapelessIngredients) {
            this.shaped = shaped;
            this.resultAmount = resultAmount;
            this.shape = shape;
            this.ingredientMap = ingredientMap;
            this.shapelessIngredients = shapelessIngredients;
        }

        public Material[] getGridMaterials() {
            Material[] grid = new Material[9];
            if (shaped) {
                for (int r = 0; r < shape.length && r < 3; r++) {
                    String row = shape[r];
                    for (int c = 0; c < row.length() && c < 3; c++) {
                        char ch = row.charAt(c);
                        if (ch != ' ') {
                            grid[r * 3 + c] = ingredientMap.get(ch);
                        }
                    }
                }
            } else {
                for (int i = 0; i < shapelessIngredients.size() && i < 9; i++) {
                    grid[i] = shapelessIngredients.get(i);
                }
            }
            return grid;
        }

        public Map<Material, Integer> getRequiredCounts() {
            Map<Material, Integer> counts = new LinkedHashMap<>();
            for (Material m : getGridMaterials()) {
                if (m != null) {
                    counts.merge(m, 1, Integer::sum);
                }
            }
            return counts;
        }
    }

    private final SecurityCraftPaper plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey keycardAuthKey;
    private final List<NamespacedKey> registeredRecipes = new ArrayList<>();
    private final Map<SecurityItemType, RecipeDefinition> recipeDefinitions = new EnumMap<>(SecurityItemType.class);

    public SecurityItemFactory(SecurityCraftPaper plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "sc_item_id");
        this.keycardAuthKey = new NamespacedKey(plugin, "sc_card_readers");
    }

    public ItemStack createItem(SecurityItemType type, int amount) {
        ItemStack stack = new ItemStack(type.getMaterial(), Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack;

        NamedTextColor titleColor = switch (type.getCategory()) {
            case ACCESS_CONTROL -> NamedTextColor.AQUA;
            case DEFENSE -> NamedTextColor.RED;
            case MINES -> NamedTextColor.GOLD;
            case REINFORCED -> NamedTextColor.LIGHT_PURPLE;
            case TOOLS -> NamedTextColor.GREEN;
        };

        meta.displayName(Component.text(type.getDisplayName(), titleColor)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.BOLD, true));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("SecurityCraft • " + type.getCategory().getDisplayName(), NamedTextColor.DARK_GRAY)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(type.getDescription(), NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        if (type.isPlaceableBlock()) {
            lore.add(Component.text("▶ Place in world to register protection", NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
        } else if (type.getKeycardLevel() > 0) {
            lore.add(Component.text("⚠ Blank / Unauthenticated Card", NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("▶ Reader owner must swipe once to authenticate", NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
        } else if (type == SecurityItemType.UNIVERSAL_BLOCK_REMOVER) {
            lore.add(Component.text("⚠ OP & Staff (LuckPerms) Only", NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("▶ Right-click or Left-click protected blocks to remove", NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
        } else {
            lore.add(Component.text("▶ Right-click to use gadget", NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
        }

        meta.lore(lore);
        meta.setCustomModelData(type.getCustomModelData());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);

        if (meta instanceof BookMeta bookMeta) {
            bookMeta.setTitle("SecurityCraft Manual");
            bookMeta.setAuthor("Geforce132");
            bookMeta.addPages(
                    Component.text("Welcome to SecurityCraft for PaperMC!\n\nRight-click with this book in hand (or run /sc) to open the SecurityCraft Catalog, grab items into your real inventory, or inspect all 45 crafting recipes on Java & Bedrock!")
            );
        }

        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, type.getId());
        stack.setItemMeta(meta);
        return stack;
    }

    public SecurityItemType getType(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return null;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String id = pdc.get(itemKey, PersistentDataType.STRING);
        return SecurityItemType.fromId(id);
    }

    public boolean isType(ItemStack stack, SecurityItemType expected) {
        return getType(stack) == expected;
    }

    public boolean isKeycardAuthenticatedFor(ItemStack stack, String readerSignature) {
        if (stack == null || !stack.hasItemMeta() || readerSignature == null || readerSignature.isEmpty()) {
            return false;
        }
        String raw = stack.getItemMeta().getPersistentDataContainer().get(keycardAuthKey, PersistentDataType.STRING);
        if (raw == null || raw.isEmpty()) return false;
        for (String token : raw.split(",")) {
            if (token.equals(readerSignature)) {
                return true;
            }
        }
        return false;
    }

    public ItemStack authenticateKeycard(ItemStack stack, String readerSignature, String ownerName) {
        if (stack == null || !stack.hasItemMeta() || readerSignature == null || readerSignature.isEmpty()) {
            return stack;
        }
        SecurityItemType type = getType(stack);
        if (type == null || type.getKeycardLevel() <= 0) return stack;

        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String existing = pdc.get(keycardAuthKey, PersistentDataType.STRING);
        Set<String> tokens = new LinkedHashSet<>();
        if (existing != null && !existing.isEmpty()) {
            for (String t : existing.split(",")) {
                if (!t.isEmpty()) tokens.add(t);
            }
        }
        tokens.add(readerSignature);
        pdc.set(keycardAuthKey, PersistentDataType.STRING, String.join(",", tokens));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("SecurityCraft • " + type.getCategory().getDisplayName(), NamedTextColor.DARK_GRAY)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text(type.getDescription(), NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("✔ Authenticated Keycard (Linked Readers: " + tokens.size() + ")", NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("• Issued by " + ownerName + " [" + readerSignature.substring(0, Math.min(6, readerSignature.length())) + "]", NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    public List<NamespacedKey> getRegisteredRecipes() {
        return Collections.unmodifiableList(registeredRecipes);
    }

    public RecipeDefinition getRecipeDefinition(SecurityItemType type) {
        return recipeDefinitions.get(type);
    }

    /**
     * Unregisters old recipes first (PlugMan-safe!) and registers crafting recipes for
     * ALL 45 SecurityCraft blocks, mines, reinforced blocks, keycards, and gadgets
     * so every single item appears inside players' real Inventory Recipe Book.
     */
    public void registerRecipes() {
        unregisterRecipes();

        // === ACCESS CONTROL ===
        addShaped("recipe_keypad", SecurityItemType.KEYPAD, 1,
                new String[]{"SSS", "SRS", "SSS"},
                'S', Material.STONE_BUTTON, 'R', Material.REDSTONE);

        addShaped("recipe_keycard_reader", SecurityItemType.KEYCARD_READER, 1,
                new String[]{"III", "IRI", "SSS"},
                'I', Material.IRON_INGOT, 'R', Material.REDSTONE_TORCH, 'S', Material.STONE);

        addShaped("recipe_retinal_scanner", SecurityItemType.RETINAL_SCANNER, 1,
                new String[]{"III", "IEI", "IRI"},
                'I', Material.IRON_INGOT, 'E', Material.ENDER_EYE, 'R', Material.REDSTONE);

        addShaped("recipe_pw_chest", SecurityItemType.PASSWORD_CHEST, 1,
                new String[]{"III", "ICI", "IRI"},
                'I', Material.IRON_INGOT, 'C', Material.CHEST, 'R', Material.REDSTONE);

        addShaped("recipe_pw_furnace", SecurityItemType.PASSWORD_FURNACE, 1,
                new String[]{"III", "IFI", "IRI"},
                'I', Material.IRON_INGOT, 'F', Material.FURNACE, 'R', Material.REDSTONE);

        addShaped("recipe_username_logger", SecurityItemType.USERNAME_LOGGER, 1,
                new String[]{"IPI", "IRI", "III"},
                'I', Material.IRON_INGOT, 'P', Material.PAPER, 'R', Material.REDSTONE);

        addShaped("recipe_inventory_scanner", SecurityItemType.INVENTORY_SCANNER, 1,
                new String[]{"III", "IGI", "RCR"},
                'I', Material.IRON_INGOT, 'G', Material.GLASS_PANE, 'R', Material.REDSTONE, 'C', Material.COMPARATOR);

        // === DEFENSE & SURVEILLANCE ===
        addShaped("recipe_laser_block", SecurityItemType.LASER_BLOCK, 2,
                new String[]{"IGI", "GRG", "IGI"},
                'I', Material.IRON_INGOT, 'G', Material.RED_STAINED_GLASS, 'R', Material.REDSTONE_BLOCK);

        addShaped("recipe_security_camera", SecurityItemType.SECURITY_CAMERA, 1,
                new String[]{"III", "GCR", "III"},
                'I', Material.IRON_INGOT, 'G', Material.GLASS_PANE, 'C', Material.COMPARATOR, 'R', Material.REDSTONE);

        addShaped("recipe_cctv_monitor", SecurityItemType.CCTV_MONITOR, 1,
                new String[]{"III", "GCG", "RIR"},
                'I', Material.IRON_INGOT, 'G', Material.GLASS_PANE, 'C', Material.COMPARATOR, 'R', Material.REDSTONE);

        addShaped("recipe_alarm", SecurityItemType.ALARM, 1,
                new String[]{"IRI", "RNR", "IRI"},
                'I', Material.IRON_INGOT, 'R', Material.REDSTONE, 'N', Material.NOTE_BLOCK);

        addShaped("recipe_sentry", SecurityItemType.SENTRY, 1,
                new String[]{"IDI", "RBR", "III"},
                'I', Material.IRON_INGOT, 'D', Material.DISPENSER, 'R', Material.REDSTONE_BLOCK, 'B', Material.BOW);

        addShaped("recipe_trophy_system", SecurityItemType.TROPHY_SYSTEM, 1,
                new String[]{"IGI", "RCR", "OOO"},
                'I', Material.IRON_INGOT, 'G', Material.GOLD_INGOT, 'R', Material.REDSTONE, 'C', Material.CROSSBOW, 'O', Material.OBSIDIAN);

        addShaped("recipe_cage_trap", SecurityItemType.CAGE_TRAP, 1,
                new String[]{"BBB", "BPB", "RRR"},
                'B', Material.IRON_BARS, 'P', Material.HEAVY_WEIGHTED_PRESSURE_PLATE, 'R', Material.REDSTONE);

        addShaped("recipe_fake_water", SecurityItemType.FAKE_WATER, 2,
                new String[]{" I ", "IWI", " P "},
                'I', Material.IRON_INGOT, 'W', Material.WATER_BUCKET, 'P', Material.SPIDER_EYE);

        addShaped("recipe_fake_lava", SecurityItemType.FAKE_LAVA, 2,
                new String[]{" I ", "ILI", " G "},
                'I', Material.IRON_INGOT, 'L', Material.LAVA_BUCKET, 'G', Material.GOLDEN_APPLE);

        // === MINES & EXPLOSIVES ===
        addShaped("recipe_landmine", SecurityItemType.LANDMINE, 2,
                new String[]{" P ", "IGI"},
                'P', Material.HEAVY_WEIGHTED_PRESSURE_PLATE, 'I', Material.IRON_INGOT, 'G', Material.TNT);

        addShaped("recipe_bouncing_betty", SecurityItemType.BOUNCING_BETTY, 1,
                new String[]{" P ", "GTG", " I "},
                'P', Material.LIGHT_WEIGHTED_PRESSURE_PLATE, 'G', Material.GUNPOWDER, 'T', Material.TNT, 'I', Material.IRON_INGOT);

        addShaped("recipe_claymore", SecurityItemType.CLAYMORE, 1,
                new String[]{"R R", "ITI", "III"},
                'R', Material.REDSTONE, 'I', Material.IRON_INGOT, 'T', Material.TNT);

        addShaped("recipe_track_mine", SecurityItemType.TRACK_MINE, 4,
                new String[]{"I I", "ISI", "ITI"},
                'I', Material.IRON_INGOT, 'S', Material.STICK, 'T', Material.TNT);

        addShapeless("recipe_chest_mine", SecurityItemType.CHEST_MINE, 1,
                Material.CHEST, Material.TNT, Material.REDSTONE);

        addShapeless("recipe_furnace_mine", SecurityItemType.FURNACE_MINE, 1,
                Material.FURNACE, Material.TNT, Material.REDSTONE);

        addShaped("recipe_ims", SecurityItemType.IMS, 1,
                new String[]{"T T", "ROR", "III"},
                'T', Material.TNT, 'R', Material.REDSTONE_BLOCK, 'O', Material.OBSIDIAN, 'I', Material.IRON_INGOT);

        // === REINFORCED BLOCKS & DOORS ===
        addShaped("recipe_reinforced_door", SecurityItemType.REINFORCED_DOOR, 1,
                new String[]{"O O", "IDI", "O O"},
                'O', Material.OBSIDIAN, 'I', Material.IRON_INGOT, 'D', Material.IRON_DOOR);

        addShaped("recipe_reinforced_trapdoor", SecurityItemType.REINFORCED_TRAPDOOR, 1,
                new String[]{"O O", "ITI", "O O"},
                'O', Material.OBSIDIAN, 'I', Material.IRON_INGOT, 'T', Material.IRON_TRAPDOOR);

        addShaped("recipe_reinforced_stone", SecurityItemType.REINFORCED_STONE, 8,
                new String[]{"SSS", "SIS", "SSS"},
                'S', Material.STONE_BRICKS, 'I', Material.IRON_BLOCK);

        addShaped("recipe_reinforced_obsidian", SecurityItemType.REINFORCED_OBSIDIAN, 4,
                new String[]{"OOO", "OIO", "OOO"},
                'O', Material.OBSIDIAN, 'I', Material.IRON_BLOCK);

        addShaped("recipe_reinforced_deepslate", SecurityItemType.REINFORCED_DEEPSLATE, 8,
                new String[]{"DDD", "DID", "DDD"},
                'D', Material.COBBLED_DEEPSLATE, 'I', Material.IRON_BLOCK);

        addShaped("recipe_reinforced_glass", SecurityItemType.REINFORCED_GLASS, 8,
                new String[]{"GGG", "GIG", "GGG"},
                'G', Material.GLASS, 'I', Material.IRON_INGOT);

        addShaped("recipe_reinforced_bars", SecurityItemType.REINFORCED_IRON_BARS, 8,
                new String[]{"BBB", "BIB", "BBB"},
                'B', Material.IRON_BARS, 'I', Material.IRON_INGOT);

        // === TOOLS, KEYCARDS & GADGETS ===
        addShaped("recipe_keycard_1", SecurityItemType.KEYCARD_LV1, 1,
                new String[]{"III", "PPP", "RRR"},
                'I', Material.IRON_INGOT, 'P', Material.PAPER, 'R', Material.REDSTONE);

        addShaped("recipe_keycard_2", SecurityItemType.KEYCARD_LV2, 1,
                new String[]{"GGG", "PPP", "RRR"},
                'G', Material.GOLD_INGOT, 'P', Material.PAPER, 'R', Material.REDSTONE);

        addShaped("recipe_keycard_3", SecurityItemType.KEYCARD_LV3, 1,
                new String[]{"DDD", "PPP", "RRR"},
                'D', Material.DIAMOND, 'P', Material.PAPER, 'R', Material.REDSTONE);

        addShaped("recipe_keycard_4", SecurityItemType.KEYCARD_LV4, 1,
                new String[]{"EEE", "PPP", "RRR"},
                'E', Material.EMERALD, 'P', Material.PAPER, 'R', Material.REDSTONE);

        addShaped("recipe_keycard_5", SecurityItemType.KEYCARD_LV5, 1,
                new String[]{"NNN", "PPP", "RRR"},
                'N', Material.NETHERITE_INGOT, 'P', Material.PAPER, 'R', Material.REDSTONE);

        addShaped("recipe_remover", SecurityItemType.UNIVERSAL_BLOCK_REMOVER, 1,
                new String[]{" I ", " SI", "D  "},
                'I', Material.IRON_INGOT, 'S', Material.SHEARS, 'D', Material.DIAMOND);

        addShaped("recipe_reinforcer", SecurityItemType.UNIVERSAL_BLOCK_REINFORCER, 1,
                new String[]{" II", " SI", "O  "},
                'I', Material.IRON_INGOT, 'S', Material.STICK, 'O', Material.OBSIDIAN);

        addShaped("recipe_key_changer", SecurityItemType.UNIVERSAL_KEY_CHANGER, 1,
                new String[]{" I ", "INI", " R "},
                'I', Material.IRON_INGOT, 'N', Material.NAME_TAG, 'R', Material.REDSTONE);

        addShaped("recipe_codebreaker", SecurityItemType.CODEBREAKER, 1,
                new String[]{" D ", "RCR", "IDI"},
                'D', Material.DIAMOND, 'R', Material.REDSTONE_BLOCK, 'C', Material.COMPARATOR, 'I', Material.IRON_INGOT);

        addShaped("recipe_wire_cutters", SecurityItemType.WIRE_CUTTERS, 1,
                new String[]{"I I", " S ", "R R"},
                'I', Material.IRON_INGOT, 'S', Material.SHEARS, 'R', Material.REDSTONE);

        addShaped("recipe_camera_monitor", SecurityItemType.CAMERA_MONITOR, 1,
                new String[]{"III", "IGI", "IRI"},
                'I', Material.IRON_INGOT, 'G', Material.GLASS_PANE, 'R', Material.REDSTONE);

        addShaped("recipe_mrat", SecurityItemType.MINE_REMOTE_ACCESS_TOOL, 1,
                new String[]{" R ", "ICI", " G "},
                'R', Material.REDSTONE_TORCH, 'I', Material.IRON_INGOT, 'C', Material.COMPASS, 'G', Material.GOLD_INGOT);

        addShaped("recipe_portable_radar", SecurityItemType.PORTABLE_RADAR, 1,
                new String[]{" R ", "ICI", " R "},
                'R', Material.REDSTONE, 'I', Material.IRON_INGOT, 'C', Material.CLOCK);

        addShaped("recipe_taser", SecurityItemType.TASER, 1,
                new String[]{" II", "RRI", "B  "},
                'I', Material.IRON_INGOT, 'R', Material.REDSTONE_BLOCK, 'B', Material.BLAZE_ROD);

        addShapeless("recipe_manual", SecurityItemType.SECURITYCRAFT_MANUAL, 1,
                Material.BOOK, Material.IRON_INGOT);
    }

    private CraftingBookCategory mapBookCategory(SecurityItemType.Category cat) {
        return switch (cat) {
            case REINFORCED -> CraftingBookCategory.BUILDING;
            case TOOLS -> CraftingBookCategory.EQUIPMENT;
            case ACCESS_CONTROL, DEFENSE, MINES -> CraftingBookCategory.REDSTONE;
        };
    }

    private void addShaped(String keyName, SecurityItemType result, int amount, String[] shape, Object... ingredients) {
        NamespacedKey key = new NamespacedKey(plugin, keyName);
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, createItem(result, amount));
        recipe.shape(shape);
        recipe.setCategory(mapBookCategory(result.getCategory()));
        recipe.setGroup("securitycraft_" + result.getCategory().name().toLowerCase());

        Map<Character, Material> map = new LinkedHashMap<>();
        for (int i = 0; i < ingredients.length; i += 2) {
            char c = (Character) ingredients[i];
            Material mat = (Material) ingredients[i + 1];
            recipe.setIngredient(c, mat);
            map.put(c, mat);
        }
        Bukkit.addRecipe(recipe);
        registeredRecipes.add(key);
        recipeDefinitions.put(result, new RecipeDefinition(true, amount, shape, map, Collections.emptyList()));
    }

    private void addShapeless(String keyName, SecurityItemType result, int amount, Material... ingredients) {
        NamespacedKey key = new NamespacedKey(plugin, keyName);
        Bukkit.removeRecipe(key);
        ShapelessRecipe recipe = new ShapelessRecipe(key, createItem(result, amount));
        recipe.setCategory(mapBookCategory(result.getCategory()));
        recipe.setGroup("securitycraft_" + result.getCategory().name().toLowerCase());

        List<Material> list = new ArrayList<>();
        for (Material m : ingredients) {
            recipe.addIngredient(m);
            list.add(m);
        }
        Bukkit.addRecipe(recipe);
        registeredRecipes.add(key);
        recipeDefinitions.put(result, new RecipeDefinition(false, amount, new String[0], Collections.emptyMap(), list));
    }

    public void unregisterRecipes() {
        for (NamespacedKey key : registeredRecipes) {
            Bukkit.removeRecipe(key);
        }
        registeredRecipes.clear();
        recipeDefinitions.clear();
    }
}

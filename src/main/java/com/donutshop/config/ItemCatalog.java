package com.donutshop.config;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Identifier;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Decides which items are shop-eligible, which category they belong to and what
 * their default prices are. Everything here is only used to GENERATE the default
 * config; afterwards the JSON file (and /shopadmin) is the source of truth.
 */
public final class ItemCatalog {
	private ItemCatalog() {}

	/** Operator / unobtainable / technical items. These can NEVER be bought or sold. */
	private static final Set<String> HARD_BLACKLIST = new HashSet<>(Arrays.asList(
			"air", "bedrock", "barrier", "light", "command_block", "chain_command_block",
			"repeating_command_block", "command_block_minecart", "structure_block",
			"structure_void", "jigsaw", "debug_stick", "end_portal_frame", "spawner",
			"trial_spawner", "vault", "reinforced_deepslate", "budding_amethyst",
			"chorus_plant", "frogspawn", "knowledge_book", "petrified_oak_slab",
			"player_head", "farmland", "dirt_path", "written_book", "filled_map",
			"enchanted_book", "potion", "splash_potion", "lingering_potion",
			"tipped_arrow", "test_block", "test_instance_block", "suspicious_sand",
			"suspicious_gravel", "dragon_egg", "end_gateway", "end_portal", "nether_portal"
	));

	public static boolean isHardBlacklisted(Identifier id) {
		String p = id.getPath();
		return HARD_BLACKLIST.contains(p)
				|| p.startsWith("infested_")
				|| p.endsWith("_spawn_egg")
				|| p.startsWith("debug_");
	}

	// ------------------------------------------------------------------ classification

	public static Category classify(Item item, Identifier id) {
		String p = id.getPath();
		ItemStack st = item.getDefaultStack();

		if (isArmor(p)) return Category.ARMOR;
		if (isCombat(p)) return Category.COMBAT;
		if (isTool(p)) return Category.TOOLS;
		if (isOre(p)) return Category.ORES;
		if (isMineral(p)) return Category.MINERALS;
		if (isFarming(st, p)) return Category.FARMING;
		if (st.contains(DataComponentTypes.FOOD) || p.equals("cake")) return Category.FOOD;
		if (item instanceof BlockItem) return Category.BLOCKS;
		return Category.MISC;
	}

	private static boolean isArmor(String p) {
		return p.endsWith("_helmet") || p.endsWith("_chestplate") || p.endsWith("_leggings")
				|| p.endsWith("_boots") || p.equals("elytra") || p.endsWith("_horse_armor")
				|| p.equals("wolf_armor");
	}

	private static final Set<String> COMBAT_EXACT = new HashSet<>(Arrays.asList(
			"bow", "crossbow", "trident", "mace", "shield", "arrow", "spectral_arrow",
			"totem_of_undying", "end_crystal", "tnt", "tnt_minecart", "fire_charge", "wind_charge"));

	private static boolean isCombat(String p) {
		return p.endsWith("_sword") || p.endsWith("_spear") || COMBAT_EXACT.contains(p);
	}

	private static final Set<String> TOOL_EXACT = new HashSet<>(Arrays.asList(
			"shears", "flint_and_steel", "fishing_rod", "carrot_on_a_stick",
			"warped_fungus_on_a_stick", "brush", "spyglass", "compass", "recovery_compass",
			"clock", "lead", "name_tag", "saddle"));

	private static boolean isTool(String p) {
		return p.endsWith("_pickaxe") || p.endsWith("_axe") || p.endsWith("_shovel")
				|| p.endsWith("_hoe") || p.endsWith("_bucket") || p.equals("bucket")
				|| TOOL_EXACT.contains(p);
	}

	private static boolean isOre(String p) {
		return p.endsWith("_ore") || p.startsWith("raw_") || p.equals("ancient_debris");
	}

	private static final Set<String> MINERAL_EXACT = new HashSet<>(Arrays.asList(
			"coal", "charcoal", "diamond", "emerald", "lapis_lazuli", "redstone", "quartz",
			"amethyst_shard", "netherite_scrap", "glowstone_dust", "iron_block", "gold_block",
			"diamond_block", "emerald_block", "lapis_block", "redstone_block", "coal_block",
			"netherite_block", "copper_block"));

	private static boolean isMineral(String p) {
		return p.endsWith("_ingot") || p.endsWith("_nugget") || MINERAL_EXACT.contains(p);
	}

	private static final Set<String> FARM_EXACT = new HashSet<>(Arrays.asList(
			"wheat", "hay_block", "carrot", "potato", "beetroot", "sugar_cane", "bamboo",
			"cactus", "melon", "melon_slice", "pumpkin", "kelp", "sweet_berries", "glow_berries",
			"cocoa_beans", "nether_wart", "bone_meal", "composter", "brown_mushroom",
			"red_mushroom", "crimson_fungus", "warped_fungus", "sugar", "dried_kelp_block",
			"poisonous_potato", "lily_pad", "vine", "sea_pickle", "egg"));

	private static boolean isFarming(ItemStack st, String p) {
		return p.endsWith("_seeds") || p.endsWith("_sapling") || p.equals("mangrove_propagule")
				|| FARM_EXACT.contains(p) || st.isIn(ItemTags.SAPLINGS) || st.isIn(ItemTags.FLOWERS);
	}

	// ------------------------------------------------------------------ default prices

	private static final Map<String, Double> EXPLICIT = new HashMap<>();

	private static void p(String path, double price) {
		EXPLICIT.put(path, price);
	}

	static {
		// minerals
		p("coal", 20); p("charcoal", 15); p("iron_ingot", 60); p("copper_ingot", 20);
		p("gold_ingot", 90); p("iron_nugget", 7); p("gold_nugget", 10); p("diamond", 500);
		p("emerald", 250); p("lapis_lazuli", 25); p("redstone", 15); p("quartz", 30);
		p("amethyst_shard", 35); p("netherite_scrap", 3500); p("netherite_ingot", 15000);
		p("glowstone_dust", 25); p("coal_block", 180); p("iron_block", 540); p("gold_block", 810);
		p("diamond_block", 4500); p("emerald_block", 2250); p("lapis_block", 225);
		p("redstone_block", 135); p("netherite_block", 135000); p("copper_block", 180);
		// ores
		p("coal_ore", 25); p("iron_ore", 70); p("copper_ore", 25); p("gold_ore", 110);
		p("lapis_ore", 60); p("redstone_ore", 40); p("diamond_ore", 650); p("emerald_ore", 400);
		p("deepslate_coal_ore", 30); p("deepslate_iron_ore", 80); p("deepslate_copper_ore", 30);
		p("deepslate_gold_ore", 125); p("deepslate_lapis_ore", 70); p("deepslate_redstone_ore", 45);
		p("deepslate_diamond_ore", 750); p("deepslate_emerald_ore", 450);
		p("nether_gold_ore", 90); p("nether_quartz_ore", 40); p("ancient_debris", 4000);
		p("raw_iron", 55); p("raw_copper", 15); p("raw_gold", 80);
		p("raw_iron_block", 495); p("raw_copper_block", 135); p("raw_gold_block", 720);
		// combat
		p("bow", 150); p("crossbow", 300); p("arrow", 5); p("spectral_arrow", 20);
		p("shield", 200); p("trident", 12000); p("mace", 25000); p("totem_of_undying", 2500);
		p("end_crystal", 800); p("tnt", 120); p("tnt_minecart", 250); p("fire_charge", 40);
		p("wind_charge", 60);
		// armor extras
		p("elytra", 20000); p("turtle_helmet", 600); p("wolf_armor", 1200);
		p("leather_horse_armor", 400); p("iron_horse_armor", 1000); p("golden_horse_armor", 1500);
		p("diamond_horse_armor", 3500); p("copper_horse_armor", 500); p("netherite_horse_armor", 20000);
		// tools / misc tools
		p("shears", 100); p("flint_and_steel", 80); p("fishing_rod", 60); p("brush", 150);
		p("spyglass", 300); p("compass", 120); p("recovery_compass", 2500); p("clock", 200);
		p("lead", 80); p("name_tag", 500); p("saddle", 800); p("bucket", 200);
		p("water_bucket", 220); p("lava_bucket", 300); p("milk_bucket", 230);
		p("carrot_on_a_stick", 60); p("warped_fungus_on_a_stick", 60);
		// food
		p("golden_apple", 1200); p("enchanted_golden_apple", 60000); p("golden_carrot", 300);
		p("apple", 15); p("bread", 25); p("cake", 150); p("cooked_beef", 40);
		p("cooked_porkchop", 40); p("cooked_chicken", 30); p("cooked_mutton", 35);
		p("cooked_salmon", 35); p("cooked_cod", 30); p("pumpkin_pie", 60); p("cookie", 8);
		p("glistering_melon_slice", 120); p("honey_bottle", 50);
		// farming
		p("wheat", 10); p("wheat_seeds", 5); p("carrot", 8); p("potato", 8); p("beetroot", 8);
		p("sugar_cane", 6); p("bamboo", 5); p("cactus", 6); p("melon_slice", 4); p("melon", 36);
		p("pumpkin", 20); p("kelp", 4); p("sweet_berries", 6); p("glow_berries", 10);
		p("cocoa_beans", 8); p("nether_wart", 30); p("bone_meal", 12); p("hay_block", 90);
		p("composter", 40);
		// misc valuables
		p("ender_pearl", 300); p("eye_of_ender", 550); p("blaze_rod", 150); p("blaze_powder", 80);
		p("ghast_tear", 400); p("nether_star", 25000); p("experience_bottle", 400);
		p("shulker_shell", 1500); p("shulker_box", 3200); p("heart_of_the_sea", 8000);
		p("nautilus_shell", 3000); p("dragon_egg", 100000); p("dragon_breath", 800);
		p("beacon", 30000); p("conduit", 12000); p("netherite_upgrade_smithing_template", 8000);
		p("slime_ball", 60); p("string", 8); p("leather", 25); p("feather", 8); p("bone", 12);
		p("gunpowder", 40); p("spider_eye", 20); p("rotten_flesh", 3); p("ender_chest", 900);
		p("trial_key", 800); p("ominous_trial_key", 1600); p("heavy_core", 8000);
		p("enchanting_table", 1500); p("anvil", 800); p("hopper", 160); p("piston", 90);
		p("sticky_piston", 130); p("observer", 90); p("dispenser", 80); p("dropper", 70);
		p("lodestone", 1800); p("respawn_anchor", 4000); p("netherite_horse_armor", 20000);
		p("sponge", 400); p("wet_sponge", 400); p("sea_lantern", 90); p("glowstone", 100);
		p("ice", 10); p("packed_ice", 30); p("blue_ice", 120); p("obsidian", 80);
		p("crying_obsidian", 220); p("magma_block", 40); p("soul_sand", 20); p("slime_block", 540);
		p("honey_block", 200); p("scaffolding", 12); p("ladder", 8); p("torch", 5); p("lantern", 40);
	}

	private static double nice(double v) {
		if (v >= 100) return Math.round(v / 5.0) * 5.0;
		if (v >= 10) return Math.round(v);
		return Math.max(1.0, Math.round(v * 2.0) / 2.0);
	}

	private static double materialUnit(String mat) {
		return switch (mat) {
			case "wooden" -> 8;
			case "stone" -> 6;
			case "leather" -> 12;
			case "chainmail" -> 45;
			case "copper" -> 20;
			case "iron" -> 60;
			case "golden" -> 90;
			case "diamond", "netherite" -> 500;
			default -> -1;
		};
	}

	private static double gearPrice(String path, String[][] types) {
		for (String[] t : types) {
			String suffix = "_" + t[0];
			if (path.endsWith(suffix)) {
				String mat = path.substring(0, path.length() - suffix.length());
				double unit = materialUnit(mat);
				if (unit < 0) return -1;
				double price = Double.parseDouble(t[1]) * unit * 1.4;
				if (mat.equals("netherite")) price += 15000;
				return nice(price);
			}
		}
		return -1;
	}

	private static final String[][] TOOL_TYPES = {
			{"sword", "2"}, {"pickaxe", "3"}, {"axe", "3"}, {"shovel", "1"}, {"hoe", "2"}, {"spear", "2"}};
	private static final String[][] ARMOR_TYPES = {
			{"helmet", "5"}, {"chestplate", "8"}, {"leggings", "7"}, {"boots", "4"}};

	public static double defaultBuy(Category cat, String p) {
		Double explicit = EXPLICIT.get(p);
		if (explicit != null) return explicit;

		double gear = gearPrice(p, ARMOR_TYPES);
		if (gear > 0) return gear;
		gear = gearPrice(p, TOOL_TYPES);
		if (gear > 0) return gear;

		switch (cat) {
			case BLOCKS:
				if (p.contains("netherite")) return 5000;
				if (p.contains("copper")) return 80;
				if (p.contains("log") || p.contains("stem") || p.contains("hyphae") || p.contains("wood")) return 12;
				if (p.contains("planks")) return 6;
				if (p.contains("wool") || p.contains("carpet")) return 18;
				if (p.contains("concrete")) return 16;
				if (p.contains("terracotta")) return 14;
				if (p.contains("glass")) return 10;
				if (p.contains("brick") || p.contains("polished")) return 12;
				if (p.contains("stone") || p.contains("cobble") || p.contains("deepslate") || p.contains("tuff")
						|| p.contains("andesite") || p.contains("diorite") || p.contains("granite")
						|| p.contains("basalt") || p.contains("blackstone")) return 6;
				if (p.contains("dirt") || p.contains("grass") || p.contains("sand") || p.contains("gravel")
						|| p.contains("clay") || p.contains("mud") || p.contains("netherrack")) return 5;
				if (p.contains("shulker")) return 3200;
				return 10;
			case ORES: return 60;
			case MINERALS: return 40;
			case COMBAT: return 250;
			case ARMOR: return 600;
			case TOOLS: return 200;
			case FOOD: return 20;
			case FARMING: return 12;
			default: return 40;
		}
	}

	public static double enchantedPrice(double base) {
		return nice(base * 1.5);
	}

	private static Map<String, Integer> ench(Object... kv) {
		Map<String, Integer> m = new LinkedHashMap<>();
		for (int i = 0; i + 1 < kv.length; i += 2) {
			m.put("minecraft:" + kv[i], (Integer) kv[i + 1]);
		}
		return m;
	}

	/**
	 * Enchantments that gear is sold with by default (vanilla max levels). Unknown or
	 * incompatible ids are skipped automatically when the item is created.
	 */
	public static Map<String, Integer> defaultEnchants(String p) {
		if (p.endsWith("_helmet")) return ench("protection", 4, "unbreaking", 3, "mending", 1, "respiration", 3, "aqua_affinity", 1);
		if (p.endsWith("_chestplate")) return ench("protection", 4, "unbreaking", 3, "mending", 1);
		if (p.endsWith("_leggings")) return ench("protection", 4, "unbreaking", 3, "mending", 1, "swift_sneak", 3);
		if (p.endsWith("_boots")) return ench("protection", 4, "unbreaking", 3, "mending", 1, "feather_falling", 4, "depth_strider", 3);
		if (p.equals("elytra")) return ench("unbreaking", 3, "mending", 1);
		if (p.endsWith("_sword")) return ench("sharpness", 5, "looting", 3, "fire_aspect", 2, "sweeping_edge", 3, "unbreaking", 3, "mending", 1);
		if (p.endsWith("_pickaxe")) return ench("efficiency", 5, "fortune", 3, "unbreaking", 3, "mending", 1);
		if (p.endsWith("_shovel") || p.endsWith("_hoe")) return ench("efficiency", 5, "fortune", 3, "unbreaking", 3, "mending", 1);
		if (p.endsWith("_axe")) return ench("sharpness", 5, "efficiency", 5, "unbreaking", 3, "mending", 1);
		if (p.endsWith("_spear")) return ench("lunge", 3, "unbreaking", 3, "mending", 1);
		switch (p) {
			case "bow": return ench("power", 5, "punch", 2, "flame", 1, "unbreaking", 3, "mending", 1);
			case "crossbow": return ench("quick_charge", 3, "piercing", 4, "unbreaking", 3, "mending", 1);
			case "trident": return ench("loyalty", 3, "impaling", 5, "unbreaking", 3, "mending", 1);
			case "mace": return ench("density", 5, "wind_burst", 3, "unbreaking", 3, "mending", 1);
			case "shield": return ench("unbreaking", 3, "mending", 1);
			case "fishing_rod": return ench("luck_of_the_sea", 3, "lure", 3, "unbreaking", 3, "mending", 1);
			case "shears": return ench("efficiency", 5, "unbreaking", 3, "mending", 1);
			default: return new LinkedHashMap<>();
		}
	}

	public static ShopConfig.ItemEntry defaultEntry(Item item, Identifier id, double sellRatio) {
		ShopConfig.ItemEntry e = new ShopConfig.ItemEntry();
		Category cat = classify(item, id);
		e.category = cat.name();
		e.buy = defaultBuy(cat, id.getPath());
		Map<String, Integer> enchants = defaultEnchants(id.getPath());
		if (!enchants.isEmpty()) {
			e.enchants.putAll(enchants);
			e.buy = enchantedPrice(e.buy);
		}
		e.sell = Math.max(0.0, Math.round(e.buy * sellRatio * 100.0) / 100.0);
		return e;
	}
}

package com.donutshop.config;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Formatting;

/** The nine shop categories shown in the main /shop menu. */
public enum Category {
	BLOCKS("Blocks", Items.GRASS_BLOCK, Formatting.GREEN, 20),
	ORES("Ores", Items.DIAMOND_ORE, Formatting.AQUA, 22),
	MINERALS("Minerals", Items.GOLD_INGOT, Formatting.GOLD, 24),
	COMBAT("Combat", Items.DIAMOND_SWORD, Formatting.RED, 29),
	ARMOR("Armor", Items.DIAMOND_CHESTPLATE, Formatting.BLUE, 31),
	TOOLS("Tools", Items.DIAMOND_PICKAXE, Formatting.YELLOW, 33),
	FOOD("Food", Items.COOKED_BEEF, Formatting.LIGHT_PURPLE, 38),
	FARMING("Farming", Items.WHEAT, Formatting.DARK_GREEN, 40),
	MISC("Miscellaneous", Items.ENDER_CHEST, Formatting.GRAY, 42);

	public final String display;
	public final Item icon;
	public final Formatting color;
	/** Slot in the main /shop menu. */
	public final int slot;

	Category(String display, Item icon, Formatting color, int slot) {
		this.display = display;
		this.icon = icon;
		this.color = color;
		this.slot = slot;
	}

	public static Category byName(String name) {
		if (name != null) {
			for (Category c : values()) {
				if (c.name().equalsIgnoreCase(name)) return c;
			}
		}
		return MISC;
	}
}

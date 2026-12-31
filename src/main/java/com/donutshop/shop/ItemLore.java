package com.donutshop.shop;

import com.donutshop.config.ShopConfig;
import com.donutshop.economy.Money;
import com.donutshop.gui.G;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lore lines shown on shop items: buy/sell price, durability range, trim chance, enchants. */
public final class ItemLore {
	private ItemLore() {}

	public static List<Text> build(Item item, ShopConfig.ItemEntry e, String key) {
		ShopConfig cfg = ShopConfig.get();
		List<Text> lore = new ArrayList<>();

		lore.add(G.line("Buy:  ", Formatting.GRAY, Money.format(Money.toCents(e.buy)), Formatting.GREEN));
		if (cfg.isSellable(key)) {
			lore.add(G.line("Sell: ", Formatting.GRAY, Money.format(Money.toCents(e.sell)), Formatting.GOLD));
		} else {
			lore.add(G.line("Sell: ", Formatting.GRAY, "Not sellable", Formatting.DARK_GRAY));
		}

		ItemStack def = item.getDefaultStack();
		if (def.isDamageable()) {
			String range = cfg.randomDurability.enabled
					? cfg.randomDurability.minPercent + "% - " + cfg.randomDurability.maxPercent + "%"
					: "100%";
			lore.add(G.line("Durability: ", Formatting.GRAY, range, Formatting.AQUA));
		}
		if (ItemFactory.isTrimmable(item)) {
			String chance = cfg.randomTrims.enabled ? trimPercent(cfg.randomTrims.chance) : "0%";
			lore.add(G.line("Trim chance: ", Formatting.GRAY, chance, Formatting.LIGHT_PURPLE));
		}
		if (!e.enchants.isEmpty()) {
			lore.add(G.t("Enchantments:", Formatting.GRAY));
			for (Map.Entry<String, Integer> en : e.enchants.entrySet()) {
				lore.add(G.t(" - " + G.pretty(en.getKey()) + " " + G.roman(en.getValue()), Formatting.BLUE));
			}
		}
		return lore;
	}

	private static String trimPercent(double v) {
		return (v == Math.floor(v)) ? ((int) v) + "%" : String.format(java.util.Locale.ROOT, "%.1f%%", v);
	}
}

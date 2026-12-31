package com.donutshop.shop;

import com.donutshop.DonutShopMod;
import com.donutshop.config.ShopConfig;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.item.equipment.trim.ArmorTrimMaterial;
import net.minecraft.item.equipment.trim.ArmorTrimPattern;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/** Builds the actual ItemStacks a player receives: random durability, random trim, fixed enchants. */
public final class ItemFactory {
	private ItemFactory() {}

	public static boolean isTrimmable(Item item) {
		return item.getDefaultStack().isIn(ItemTags.TRIMMABLE_ARMOR);
	}

	/** Creates the stacks for buying {@code quantity} of an item. */
	public static List<ItemStack> create(Item item, int quantity, ShopConfig.ItemEntry entry) {
		List<ItemStack> out = new ArrayList<>();
		int maxCount = item.getDefaultStack().getMaxCount();
		int remaining = quantity;
		while (remaining > 0) {
			int n = Math.min(maxCount, remaining);
			ItemStack stack = item.getDefaultStack();
			stack.setCount(n);
			decorate(stack, entry);
			out.add(stack);
			remaining -= n;
		}
		return out;
	}

	private static void decorate(ItemStack stack, ShopConfig.ItemEntry entry) {
		ShopConfig cfg = ShopConfig.get();
		Random random = ThreadLocalRandom.current();

		applyEnchants(stack, entry.enchants);

		if (cfg.randomDurability.enabled && stack.isDamageable()) {
			int min = cfg.randomDurability.minPercent;
			int max = cfg.randomDurability.maxPercent;
			double pct = min + random.nextDouble() * (max - min);
			int maxDamage = stack.getMaxDamage();
			int keep = (int) Math.max(1, Math.round(maxDamage * pct / 100.0));
			stack.setDamage(Math.max(0, Math.min(maxDamage - 1, maxDamage - keep)));
		}

		if (cfg.randomTrims.enabled && isTrimmableStack(stack)
				&& random.nextDouble() * 100.0 < cfg.randomTrims.chance) {
			applyRandomTrim(stack, random);
		}
	}

	private static boolean isTrimmableStack(ItemStack stack) {
		return stack.isIn(ItemTags.TRIMMABLE_ARMOR);
	}

	private static void applyRandomTrim(ItemStack stack, Random random) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return;
		Registry<ArmorTrimPattern> patterns = server.getRegistryManager().getOrThrow(RegistryKeys.TRIM_PATTERN);
		Registry<ArmorTrimMaterial> materials = server.getRegistryManager().getOrThrow(RegistryKeys.TRIM_MATERIAL);
		List<Identifier> patternIds = new ArrayList<>(patterns.getIds());
		List<Identifier> materialIds = new ArrayList<>(materials.getIds());
		if (patternIds.isEmpty() || materialIds.isEmpty()) return;

		Optional<? extends RegistryEntry<ArmorTrimPattern>> pattern =
				patterns.getEntry(patternIds.get(random.nextInt(patternIds.size())));
		Optional<? extends RegistryEntry<ArmorTrimMaterial>> material =
				materials.getEntry(materialIds.get(random.nextInt(materialIds.size())));
		if (pattern.isPresent() && material.isPresent()) {
			stack.set(DataComponentTypes.TRIM, new ArmorTrim(material.get(), pattern.get()));
		}
	}

	/** Applies configured enchantments, skipping unknown ids, unsupported items and conflicting pairs. */
	public static void applyEnchants(ItemStack stack, Map<String, Integer> enchants) {
		if (enchants == null || enchants.isEmpty()) return;
		MinecraftServer server = DonutShopMod.server();
		if (server == null || !EnchantmentHelper.canHaveEnchantments(stack)) return;
		Registry<Enchantment> registry = server.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);

		List<RegistryEntry<Enchantment>> applied = new ArrayList<>();
		for (Map.Entry<String, Integer> en : enchants.entrySet()) {
			Identifier id = Identifier.tryParse(en.getKey());
			if (id == null) continue;
			Optional<? extends RegistryEntry<Enchantment>> opt = registry.getEntry(id);
			if (opt.isEmpty()) continue;
			RegistryEntry<Enchantment> entry = opt.get();
			if (!entry.value().isAcceptableItem(stack)) continue;
			boolean conflict = false;
			for (RegistryEntry<Enchantment> other : applied) {
				if (!Enchantment.canBeCombined(entry, other)) {
					conflict = true;
					break;
				}
			}
			if (conflict) continue;
			int level = Math.max(1, Math.min(entry.value().getMaxLevel(), en.getValue() == null ? 1 : en.getValue()));
			stack.addEnchantment(entry, level);
			applied.add(entry);
		}
	}
}

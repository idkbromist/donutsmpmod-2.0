package com.donutshop.config;

import com.donutshop.DonutShopMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * config/donutshop.json. Every shop item gets an entry with category, buy price,
 * sell price and optional fixed enchantments. Edit the file and run
 * /shopadmin reload, or use the /shopadmin commands.
 */
public final class ShopConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static ShopConfig instance = new ShopConfig();

	// ---- settings ----
	/** Money given to a player the first time their balance is read (dollars). */
	public double startingBalance = 1000.0;
	/** Internal config schema version (used to upgrade old configs). */
	public int configVersion = 0;
	/** Tax (percent) the BUYER pays on /ah purchases and when placing /order orders. */
	public double taxPercent = 2.0;
	/** Sell price = buy price * ratio when the config is first generated for an item. */
	public double defaultSellRatio = 0.25;
	/** Damaged tools/armor sell for proportionally less. */
	public boolean scaleSellByDurability = true;
	public TrimSettings randomTrims = new TrimSettings();
	public DurabilitySettings randomDurability = new DurabilitySettings();

	/** Items that can't be bought (they are hidden from /shop). Registry ids like "minecraft:tnt". */
	public Set<String> buyBlacklist = new TreeSet<>();
	/** Items that can't be sold in /sell. */
	public Set<String> sellBlacklist = new TreeSet<>();
	/** Items removed from the shop completely (not re-added when new items are auto-populated). */
	public Set<String> removedItems = new TreeSet<>();

	public Map<String, ItemEntry> items = new TreeMap<>();

	public static class TrimSettings {
		public boolean enabled = true;
		/** Percent chance (0-100) that a bought armor piece gets a random trim. */
		public double chance = 55.0;
	}

	public static class DurabilitySettings {
		public boolean enabled = true;
		/** Purchased tools/weapons/armor get a random durability between min% and max% of full. */
		public int minPercent = 45;
		public int maxPercent = 100;
	}

	public static class ItemEntry {
		public String category = "MISC";
		public double buy = 10.0;
		public double sell = 2.5;
		/** Enchantment id -> level (1-4) applied to every purchased copy. */
		public Map<String, Integer> enchants = new LinkedHashMap<>();

		public Category category() {
			return Category.byName(category);
		}
	}

	public record Listing(Item item, String key, ItemEntry entry) {}

	// ------------------------------------------------------------------ access

	public static ShopConfig get() {
		return instance;
	}

	public long startingCents() {
		return Math.round(startingBalance * 100.0);
	}

	public ItemEntry entry(String key) {
		return items.get(key);
	}

	public boolean isBuyable(String key) {
		ItemEntry e = items.get(key);
		return e != null && e.buy > 0 && !buyBlacklist.contains(key);
	}

	public boolean isSellable(String key) {
		ItemEntry e = items.get(key);
		return e != null && e.sell > 0 && !sellBlacklist.contains(key);
	}

	/** Purchasable items of one category, sorted by registry id. */
	public List<Listing> listing(Category category) {
		List<Listing> out = new ArrayList<>();
		for (Map.Entry<String, ItemEntry> en : items.entrySet()) {
			ItemEntry e = en.getValue();
			if (e.category() != category || !isBuyable(en.getKey())) continue;
			Identifier id = Identifier.tryParse(en.getKey());
			if (id == null) continue;
			Optional<Item> item = Registries.ITEM.getOptionalValue(id);
			if (item.isEmpty()) continue;
			out.add(new Listing(item.get(), en.getKey(), e));
		}
		out.sort(Comparator.comparing(Listing::key));
		return out;
	}

	// ------------------------------------------------------------------ load / save

	public static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("donutshop.json");
	}

	/** (Re)loads the config from disk, auto-populates any missing items and writes it back. */
	public static void load() {
		Path path = file();
		ShopConfig loaded = null;
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				loaded = GSON.fromJson(reader, ShopConfig.class);
			} catch (Exception e) {
				DonutShopMod.LOGGER.error("Could not read donutshop.json - keeping a backup and regenerating", e);
				try {
					Files.move(path, path.resolveSibling("donutshop.json.broken"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
				}
			}
		}
		if (loaded == null) loaded = new ShopConfig();
		loaded.normalize();
		int added = loaded.populate();
		instance = loaded;
		loaded.save();
		DonutShopMod.LOGGER.info("Donut Shop config loaded: {} items ({} newly added).", loaded.items.size(), added);
	}

	public void save() {
		try {
			Path path = file();
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(this), StandardCharsets.UTF_8);
		} catch (IOException e) {
			DonutShopMod.LOGGER.error("Could not save donutshop.json", e);
		}
	}

	private void normalize() {
		if (randomTrims == null) randomTrims = new TrimSettings();
		if (randomDurability == null) randomDurability = new DurabilitySettings();
		randomTrims.chance = Math.max(0.0, Math.min(100.0, randomTrims.chance));
		randomDurability.minPercent = Math.max(1, Math.min(100, randomDurability.minPercent));
		randomDurability.maxPercent = Math.max(randomDurability.minPercent, Math.min(100, randomDurability.maxPercent));
		if (startingBalance < 0) startingBalance = 0;
		if (defaultSellRatio < 0) defaultSellRatio = 0;
		taxPercent = Math.max(0.0, Math.min(100.0, taxPercent));
		buyBlacklist = buyBlacklist == null ? new TreeSet<>() : new TreeSet<>(buyBlacklist);
		sellBlacklist = sellBlacklist == null ? new TreeSet<>() : new TreeSet<>(sellBlacklist);
		removedItems = removedItems == null ? new TreeSet<>() : new TreeSet<>(removedItems);
		Map<String, ItemEntry> clean = new TreeMap<>();
		if (items != null) {
			for (Map.Entry<String, ItemEntry> en : items.entrySet()) {
				ItemEntry e = en.getValue();
				if (e == null) continue;
				if (e.enchants == null) e.enchants = new LinkedHashMap<>();
				if (e.category == null) e.category = "MISC";
				e.buy = Math.max(0.0, e.buy);
				e.sell = Math.max(0.0, e.sell);
				Identifier id = Identifier.tryParse(en.getKey());
				if (id != null && ItemCatalog.isHardBlacklisted(id)) continue; // never allowed
				clean.put(en.getKey(), e);
			}
		}
		items = clean;

		// v2: gear now comes pre-enchanted (vanilla max levels). Upgrade configs from v1.
		if (configVersion < 2) {
			for (Map.Entry<String, ItemEntry> en : items.entrySet()) {
				ItemEntry e = en.getValue();
				Identifier id = Identifier.tryParse(en.getKey());
				if (id == null || !e.enchants.isEmpty()) continue;
				Map<String, Integer> defaults = ItemCatalog.defaultEnchants(id.getPath());
				if (defaults.isEmpty()) continue;
				e.enchants.putAll(defaults);
				e.buy = ItemCatalog.enchantedPrice(e.buy);
				e.sell = Math.round(e.buy * defaultSellRatio * 100.0) / 100.0;
			}
			configVersion = 2;
		}
	}

	/** Adds default entries for every obtainable registered item that isn't configured yet. */
	private int populate() {
		int added = 0;
		for (Item item : Registries.ITEM) {
			Identifier id = Registries.ITEM.getId(item);
			if (ItemCatalog.isHardBlacklisted(id)) continue;
			String key = id.toString();
			if (items.containsKey(key) || removedItems.contains(key)) continue;
			items.put(key, ItemCatalog.defaultEntry(item, id, defaultSellRatio));
			added++;
		}
		return added;
	}

	/** Creates an entry for an item that was removed earlier (used by /shopadmin setbuy / setsell). */
	public ItemEntry ensureEntry(Item item, Identifier id) {
		String key = id.toString();
		ItemEntry e = items.get(key);
		if (e == null) {
			e = ItemCatalog.defaultEntry(item, id, defaultSellRatio);
			items.put(key, e);
		}
		removedItems.remove(key);
		return e;
	}
}

package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.config.ShopConfig;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * /shopadmin enchants &lt;item&gt; - toggles the enchantments (levels 1-4) that every purchased
 * copy of the item comes with. Only enchantments that fit the item are listed, and an
 * enchantment that conflicts with an enabled one can't be switched on.
 */
public final class EnchantAdminGui extends ChestGui {
	private static final int FIRST_ENCHANT_SLOT = 9;
	private static final int MAX_ENCHANT_SLOTS = 36;
	private static final int PREVIEW_SLOT = 4;
	private static final int CLEAR_SLOT = 45;
	private static final int DONE_SLOT = 49;

	private record Ench(String id, RegistryEntry<Enchantment> entry) {}

	private final Item item;
	private final String key;
	private final ShopConfig.ItemEntry config;
	private final List<Ench> compatible = new ArrayList<>();

	private EnchantAdminGui(int syncId, PlayerInventory inv, ServerPlayerEntity player, Item item, String key,
							ShopConfig.ItemEntry config) {
		super(syncId, inv, player);
		this.item = item;
		this.key = key;
		this.config = config;
		loadCompatible();
		render();
	}

	public static void open(ServerPlayerEntity player, Item item, String key, ShopConfig.ItemEntry config) {
		ChestGui.open(player, G.bold("Enchants: " + item.getName().getString(), Formatting.LIGHT_PURPLE),
				(syncId, inv, p) -> new EnchantAdminGui(syncId, inv, player, item, key, config));
	}

	private void loadCompatible() {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return;
		Registry<Enchantment> registry = server.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		ItemStack sample = item.getDefaultStack();
		for (Identifier id : registry.getIds()) {
			Optional<? extends RegistryEntry<Enchantment>> opt = registry.getEntry(id);
			if (opt.isEmpty()) continue;
			RegistryEntry<Enchantment> entry = opt.get();
			if (entry.value().isAcceptableItem(sample)) {
				compatible.add(new Ench(id.toString(), entry));
			}
		}
		compatible.sort(Comparator.comparing(Ench::id));
		while (compatible.size() > MAX_ENCHANT_SLOTS) compatible.remove(compatible.size() - 1);
	}

	/** Names of enabled enchantments that conflict with {@code candidate}. */
	private List<String> conflictsWith(Ench candidate) {
		List<String> out = new ArrayList<>();
		for (Ench other : compatible) {
			if (other.id().equals(candidate.id())) continue;
			if (config.enchants.getOrDefault(other.id(), 0) <= 0) continue;
			if (!Enchantment.canBeCombined(candidate.entry(), other.entry())) {
				out.add(G.pretty(other.id()));
			}
		}
		return out;
	}

	private int maxLevel(Ench e) {
		return Math.max(1, e.entry().value().getMaxLevel());
	}

	private void render() {
		Inventory in = getInventory();
		G.fill(in);

		ItemStack preview = item.getDefaultStack();
		List<Text> pl = new ArrayList<>();
		pl.add(G.t("Every purchased copy gets the enabled", Formatting.GRAY));
		pl.add(G.t("enchantments. Changes save instantly.", Formatting.GRAY));
		pl.add(Text.empty());
		pl.add(G.t("Left click: +1 level (wraps to off)", Formatting.YELLOW));
		pl.add(G.t("Right click: -1 level", Formatting.YELLOW));
		pl.add(G.t("Shift click: toggle on/off", Formatting.YELLOW));
		preview.set(DataComponentTypes.CUSTOM_NAME, G.bold(item.getName().getString(), Formatting.LIGHT_PURPLE));
		preview.set(DataComponentTypes.LORE, new LoreComponent(pl));
		in.setStack(PREVIEW_SLOT, preview);

		if (compatible.isEmpty()) {
			in.setStack(22, G.icon(Items.BARRIER, G.bold("No compatible enchantments", Formatting.RED), List.of()));
		}

		for (int i = 0; i < compatible.size(); i++) {
			Ench e = compatible.get(i);
			int level = config.enchants.getOrDefault(e.id(), 0);
			String name = G.pretty(e.id());
			int max = maxLevel(e);
			ItemStack icon;
			if (level > 0) {
				icon = G.icon(Items.ENCHANTED_BOOK, G.bold(name + " " + G.roman(level), Formatting.GREEN),
						List.of(G.line("Level: ", Formatting.GRAY, level + " / " + max, Formatting.GREEN),
								Text.empty(),
								G.t("Left click: higher level", Formatting.YELLOW),
								G.t("Right click: lower level", Formatting.YELLOW)));
				G.glow(icon);
			} else {
				List<String> conflicts = conflictsWith(e);
				if (conflicts.isEmpty()) {
					icon = G.icon(Items.BOOK, G.bold(name, Formatting.GRAY),
							List.of(G.t("Disabled (max level " + max + ")", Formatting.DARK_GRAY),
									Text.empty(),
									G.t("Left click to enable", Formatting.YELLOW)));
				} else {
					icon = G.icon(Items.BARRIER, G.bold(name, Formatting.RED),
							List.of(G.t("Conflicts with enabled:", Formatting.RED),
									G.t(String.join(", ", conflicts), Formatting.GRAY),
									G.t("Disable those first.", Formatting.DARK_GRAY)));
				}
			}
			in.setStack(FIRST_ENCHANT_SLOT + i, icon);
		}

		in.setStack(CLEAR_SLOT, G.icon(Items.LAVA_BUCKET, G.bold("Clear all", Formatting.RED),
				List.of(G.t("Remove every enchantment", Formatting.GRAY))));
		in.setStack(DONE_SLOT, G.icon(Items.EMERALD, G.bold("Done", Formatting.GREEN), List.of()));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		if (slot == DONE_SLOT) {
			player.closeHandledScreen();
			return;
		}
		if (slot == CLEAR_SLOT) {
			config.enchants.clear();
			ShopConfig.get().save();
			render();
			return;
		}
		int idx = slot - FIRST_ENCHANT_SLOT;
		if (idx < 0 || idx >= compatible.size()) return;

		Ench e = compatible.get(idx);
		int current = config.enchants.getOrDefault(e.id(), 0);
		int max = maxLevel(e);
		int next;
		if (type == SlotActionType.QUICK_MOVE) {
			next = current > 0 ? 0 : 1;
		} else if (button == 1) {
			next = Math.max(0, current - 1);
		} else {
			next = current + 1;
			if (next > max) next = 0;
		}

		if (current == 0 && next > 0) {
			List<String> conflicts = conflictsWith(e);
			if (!conflicts.isEmpty()) {
				G.msg(player, G.t(G.pretty(e.id()) + " conflicts with " + String.join(", ", conflicts) + ".", Formatting.RED));
				G.fail(player);
				return;
			}
		}

		if (next == 0) {
			config.enchants.remove(e.id());
		} else {
			config.enchants.put(e.id(), next);
		}
		ShopConfig.get().save();
		render();
	}

	/** For /shopadmin feedback. */
	public static String describe(Map<String, Integer> enchants) {
		if (enchants.isEmpty()) return "none";
		List<String> parts = new ArrayList<>();
		for (Map.Entry<String, Integer> en : enchants.entrySet()) {
			parts.add(G.pretty(en.getKey()) + " " + G.roman(en.getValue()));
		}
		return String.join(", ", parts);
	}
}

package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.economy.Economy;
import com.donutshop.economy.Money;
import com.donutshop.market.Market;
import net.minecraft.component.DataComponentTypes;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Step 2 of /order new: choose the enchantments the order requires (vanilla max levels,
 * conflicting enchantments are blocked), then place the order.
 */
public final class OrderCreateGui extends ChestGui {
	private static final int FIRST_ENCHANT_SLOT = 9;
	private static final int MAX_ENCHANT_SLOTS = 36;
	private static final int PREVIEW_SLOT = 4;
	private static final int CANCEL_SLOT = 45;
	private static final int CONFIRM_SLOT = 49;

	private record Ench(String id, RegistryEntry<Enchantment> entry) {}

	private final Item item;
	private final int qty;
	private final long priceEach;
	private final Map<String, Integer> selected = new LinkedHashMap<>();
	private final List<Ench> compatible = new ArrayList<>();

	private OrderCreateGui(int syncId, PlayerInventory inv, ServerPlayerEntity player, Item item, int qty, long priceEach) {
		super(syncId, inv, player);
		this.item = item;
		this.qty = qty;
		this.priceEach = priceEach;
		loadCompatible();
		render();
	}

	public static void open(ServerPlayerEntity player, Item item, int qty, long priceEach) {
		ChestGui.open(player, G.bold("New Order: " + item.getName().getString(), Formatting.AQUA),
				(syncId, inv, p) -> new OrderCreateGui(syncId, inv, player, item, qty, priceEach));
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
			if (entry.value().isAcceptableItem(sample)) compatible.add(new Ench(id.toString(), entry));
		}
		compatible.sort(Comparator.comparing(Ench::id));
		while (compatible.size() > MAX_ENCHANT_SLOTS) compatible.remove(compatible.size() - 1);
	}

	private List<String> conflictsWith(Ench candidate) {
		List<String> out = new ArrayList<>();
		for (Ench other : compatible) {
			if (other.id().equals(candidate.id())) continue;
			if (selected.getOrDefault(other.id(), 0) <= 0) continue;
			if (!Enchantment.canBeCombined(candidate.entry(), other.entry())) out.add(G.pretty(other.id()));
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
		preview.setCount(Math.max(1, Math.min(preview.getMaxCount(), qty)));
		List<Text> pl = new ArrayList<>();
		pl.add(G.line("Amount: ", Formatting.GRAY, Integer.toString(qty), Formatting.WHITE));
		pl.add(G.line("Price each: ", Formatting.GRAY, Money.format(priceEach), Formatting.GREEN));
		pl.add(Text.empty());
		pl.add(G.t("Pick the enchantments you want.", Formatting.GRAY));
		pl.add(G.t("Left click: +1 level  |  Right click: -1", Formatting.YELLOW));
		pl.add(G.t("Shift click: toggle on/off", Formatting.YELLOW));
		preview.set(DataComponentTypes.CUSTOM_NAME, G.bold(item.getName().getString(), Formatting.AQUA));
		in.setStack(PREVIEW_SLOT, G.withLore(preview, pl));

		for (int i = 0; i < MAX_ENCHANT_SLOTS; i++) in.setStack(FIRST_ENCHANT_SLOT + i, ItemStack.EMPTY);
		if (compatible.isEmpty()) {
			in.setStack(22, G.icon(Items.BARRIER, G.bold("No enchantments for this item", Formatting.RED), List.of()));
		}
		for (int i = 0; i < compatible.size(); i++) {
			Ench e = compatible.get(i);
			int level = selected.getOrDefault(e.id(), 0);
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
							List.of(G.t("Not required (max level " + max + ")", Formatting.DARK_GRAY),
									Text.empty(),
									G.t("Left click to require", Formatting.YELLOW)));
				} else {
					icon = G.icon(Items.BARRIER, G.bold(name, Formatting.RED),
							List.of(G.t("Conflicts with:", Formatting.RED),
									G.t(String.join(", ", conflicts), Formatting.GRAY)));
				}
			}
			in.setStack(FIRST_ENCHANT_SLOT + i, icon);
		}

		long subtotal = priceEach * qty;
		long tax = Market.tax(subtotal);
		long balance = Economy.balance(DonutShopMod.server(), player.getUuid());
		List<Text> cl = new ArrayList<>();
		cl.add(G.line("Order: ", Formatting.GRAY, qty + "x " + item.getName().getString(), Formatting.WHITE));
		cl.add(G.line("Subtotal: ", Formatting.GRAY, Money.format(subtotal), Formatting.GREEN));
		if (tax > 0) cl.add(G.line("Tax: ", Formatting.GRAY, "+" + Money.format(tax), Formatting.RED));
		cl.add(G.line("Total held: ", Formatting.GRAY, Money.format(subtotal + tax), Formatting.GOLD));
		cl.add(G.line("Your balance: ", Formatting.GRAY, Money.format(balance), Formatting.WHITE));
		in.setStack(CONFIRM_SLOT, G.icon(Items.LIME_CONCRETE, G.bold("Place Order", Formatting.GREEN), cl));
		in.setStack(CANCEL_SLOT, G.icon(Items.RED_CONCRETE, G.bold("Cancel", Formatting.RED), List.of()));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		if (slot == CANCEL_SLOT) {
			player.closeHandledScreen();
			return;
		}
		if (slot == CONFIRM_SLOT) {
			String err = Market.createOrder(player, item, selected, qty, priceEach);
			if (err != null) {
				G.msg(player, G.t(err, Formatting.RED));
				G.fail(player);
			} else {
				G.msg(player, G.t("Order placed for " + qty + "x " + item.getName().getString() + " at "
						+ Money.format(priceEach) + " each.", Formatting.GREEN));
				G.success(player);
				OrdersGui.open(player, null, true, 0);
			}
			return;
		}
		int idx = slot - FIRST_ENCHANT_SLOT;
		if (idx < 0 || idx >= compatible.size()) return;

		Ench e = compatible.get(idx);
		int current = selected.getOrDefault(e.id(), 0);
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
		if (next == 0) selected.remove(e.id());
		else selected.put(e.id(), next);
		render();
	}
}

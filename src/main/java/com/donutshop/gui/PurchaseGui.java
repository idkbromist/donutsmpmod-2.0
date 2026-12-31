package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.config.Category;
import com.donutshop.config.ShopConfig;
import com.donutshop.economy.Economy;
import com.donutshop.economy.Money;
import com.donutshop.shop.ItemFactory;
import com.donutshop.shop.ItemLore;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/** Purchase confirmation menu with 1 / 8 / 16 / 32 / 64 stack-size selectors. */
public final class PurchaseGui extends ChestGui {
	private static final int[] QUANTITIES = {1, 8, 16, 32, 64};
	private static final int[] QUANTITY_SLOTS = {20, 21, 22, 23, 24};
	private static final int PREVIEW_SLOT = 13;
	private static final int BALANCE_SLOT = 4;
	private static final int CONFIRM_SLOT = 39;
	private static final int CANCEL_SLOT = 41;
	private static final int BACK_SLOT = 49;

	private final Item item;
	private final String key;
	private final Category category;
	private final int page;
	private int quantity;

	private PurchaseGui(int syncId, PlayerInventory inv, ServerPlayerEntity player,
						Item item, String key, int quantity, Category category, int page) {
		super(syncId, inv, player);
		this.item = item;
		this.key = key;
		this.quantity = quantity;
		this.category = category;
		this.page = page;
		render();
	}

	public static void open(ServerPlayerEntity player, Item item, String key, int quantity, Category category, int page) {
		ChestGui.open(player, G.bold("Confirm Purchase", Formatting.GREEN),
				(syncId, inv, p) -> new PurchaseGui(syncId, inv, player, item, key, quantity, category, page));
	}

	private long unitCents() {
		ShopConfig.ItemEntry e = ShopConfig.get().entry(key);
		return e == null ? 0 : Money.toCents(e.buy);
	}

	private void render() {
		Inventory in = getInventory();
		G.fill(in);
		ShopConfig cfg = ShopConfig.get();
		ShopConfig.ItemEntry entry = cfg.entry(key);
		MinecraftServer server = DonutShopMod.server();
		long balance = Economy.balance(server, player.getUuid());

		if (entry == null || !cfg.isBuyable(key)) {
			in.setStack(PREVIEW_SLOT, G.icon(Items.BARRIER, G.bold("No longer for sale", Formatting.RED), List.of()));
			in.setStack(BACK_SLOT, G.icon(Items.ARROW, G.bold("Back", Formatting.RED), List.of()));
			return;
		}

		long total = unitCents() * quantity;

		in.setStack(BALANCE_SLOT, G.icon(Items.GOLD_INGOT, G.bold("Your Balance", Formatting.GOLD),
				List.of(G.t(Money.format(balance), Formatting.GREEN))));

		ItemStack preview = item.getDefaultStack();
		List<Text> lore = new ArrayList<>(ItemLore.build(item, entry, key));
		lore.add(Text.empty());
		lore.add(G.line("Quantity: ", Formatting.GRAY, "x" + quantity, Formatting.WHITE));
		lore.add(G.line("Total: ", Formatting.GRAY, Money.format(total), Formatting.GREEN));
		preview.set(DataComponentTypes.LORE, new LoreComponent(lore));
		in.setStack(PREVIEW_SLOT, preview);

		for (int i = 0; i < QUANTITIES.length; i++) {
			int q = QUANTITIES[i];
			boolean selected = q == quantity;
			ItemStack sel = G.icon(Items.PAPER,
					G.bold("x" + q, selected ? Formatting.GREEN : Formatting.YELLOW),
					List.of(G.t(selected ? "Selected" : "Click to select", selected ? Formatting.GREEN : Formatting.GRAY),
							G.line("Cost: ", Formatting.GRAY, Money.format(unitCents() * q), Formatting.GOLD)));
			sel.setCount(q);
			if (selected) G.glow(sel);
			in.setStack(QUANTITY_SLOTS[i], sel);
		}

		boolean canAfford = balance >= total;
		in.setStack(CONFIRM_SLOT, G.icon(canAfford ? Items.LIME_CONCRETE : Items.GRAY_CONCRETE,
				G.bold(canAfford ? "Confirm Purchase" : "Not enough money", canAfford ? Formatting.GREEN : Formatting.RED),
				List.of(G.line("Buy ", Formatting.GRAY, "x" + quantity + " " + item.getName().getString(), Formatting.WHITE),
						G.line("Price: ", Formatting.GRAY, Money.format(total), Formatting.GOLD),
						G.line("Balance after: ", Formatting.GRAY, Money.format(balance - total), canAfford ? Formatting.GREEN : Formatting.RED))));
		in.setStack(CANCEL_SLOT, G.icon(Items.RED_CONCRETE, G.bold("Cancel", Formatting.RED), List.of()));
		in.setStack(BACK_SLOT, G.icon(Items.ARROW, G.bold("Back", Formatting.RED),
				List.of(G.t("Return to " + category.display, Formatting.GRAY))));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		for (int i = 0; i < QUANTITY_SLOTS.length; i++) {
			if (QUANTITY_SLOTS[i] == slot) {
				quantity = QUANTITIES[i];
				render();
				return;
			}
		}
		switch (slot) {
			case CONFIRM_SLOT -> tryBuy();
			case CANCEL_SLOT, BACK_SLOT -> ShopCategoryGui.open(player, category, page);
			default -> {
			}
		}
	}

	private void tryBuy() {
		ShopConfig cfg = ShopConfig.get();
		ShopConfig.ItemEntry entry = cfg.entry(key);
		MinecraftServer server = DonutShopMod.server();
		if (entry == null || !cfg.isBuyable(key) || server == null) {
			G.msg(player, G.t("That item is no longer for sale.", Formatting.RED));
			G.fail(player);
			render();
			return;
		}

		long total = unitCents() * quantity;
		List<ItemStack> stacks = ItemFactory.create(item, quantity, entry);

		if (!fits(player.getInventory(), stacks)) {
			G.msg(player, G.t("Not enough inventory space for x" + quantity + ".", Formatting.RED));
			G.fail(player);
			return;
		}
		if (!Economy.take(server, player.getUuid(), total)) {
			G.msg(player, G.t("You can't afford that. It costs " + Money.format(total) + ".", Formatting.RED));
			G.fail(player);
			render();
			return;
		}

		for (ItemStack stack : stacks) {
			player.getInventory().offerOrDrop(stack);
		}
		G.msg(player, G.t("Bought x" + quantity + " " + item.getName().getString() + " for "
				+ Money.format(total) + ".", Formatting.GREEN));
		G.success(player);
		render();
	}

	/** Dry-run: would these stacks fit in the player's main inventory (hotbar + 27 slots)? */
	private static boolean fits(PlayerInventory inv, List<ItemStack> stacks) {
		List<ItemStack> sim = new ArrayList<>();
		for (ItemStack s : inv.getMainStacks()) sim.add(s.copy());
		for (ItemStack incoming : stacks) {
			ItemStack rem = incoming.copy();
			for (ItemStack s : sim) {
				if (rem.isEmpty()) break;
				if (!s.isEmpty() && s.getCount() < s.getMaxCount() && ItemStack.areItemsAndComponentsEqual(s, rem)) {
					int move = Math.min(rem.getCount(), s.getMaxCount() - s.getCount());
					s.increment(move);
					rem.decrement(move);
				}
			}
			for (int i = 0; i < sim.size() && !rem.isEmpty(); i++) {
				if (sim.get(i).isEmpty()) {
					int move = Math.min(rem.getCount(), rem.getMaxCount());
					sim.set(i, rem.copyWithCount(move));
					rem.decrement(move);
				}
			}
			if (!rem.isEmpty()) return false;
		}
		return true;
	}
}

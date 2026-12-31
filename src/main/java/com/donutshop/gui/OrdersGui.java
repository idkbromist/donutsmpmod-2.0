package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.economy.Money;
import com.donutshop.market.Market;
import com.donutshop.market.MarketState;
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
import java.util.Map;

/** /orders - every open buy order. Also used for "Your Orders". */
public final class OrdersGui extends ChestGui {
	private static final int PER_PAGE = 45;
	private static final int BACK_SLOT = 45;
	private static final int PREV_SLOT = 47;
	private static final int REFRESH_SLOT = 48;
	private static final int MINE_SLOT = 49;
	private static final int NEW_SLOT = 50;
	private static final int NEXT_SLOT = 51;
	private static final int HELP_SLOT = 53;

	private final String query;
	private final boolean mine;
	private int page;
	private List<MarketState.Order> list = new ArrayList<>();

	private OrdersGui(int syncId, PlayerInventory inv, ServerPlayerEntity player, String query, boolean mine, int page) {
		super(syncId, inv, player);
		this.query = query;
		this.mine = mine;
		this.page = page;
		reload();
	}

	public static void open(ServerPlayerEntity player, String query, boolean mine, int page) {
		String title = mine ? "Your Orders"
				: (query == null || query.isBlank()) ? "Orders" : "Orders: " + query;
		ChestGui.open(player, G.bold(title, Formatting.AQUA),
				(syncId, inv, p) -> new OrdersGui(syncId, inv, player, query, mine, page));
	}

	private int pages() {
		return Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
	}

	private void reload() {
		MinecraftServer server = DonutShopMod.server();
		if (server != null) {
			list = Market.orders(server, query, mine ? player.getUuid() : null);
		}
		page = Math.max(0, Math.min(pages() - 1, page));
		render();
	}

	private static int stashCount(MarketState.Order o) {
		int n = 0;
		for (ItemStack s : o.stash) n += s.getCount();
		return n;
	}

	private static void enchantLines(List<Text> lore, MarketState.Order o) {
		if (o.enchants.isEmpty()) return;
		lore.add(G.t("Required enchantments:", Formatting.GRAY));
		for (Map.Entry<String, Integer> en : o.enchants.entrySet()) {
			lore.add(G.t(" - " + G.pretty(en.getKey()) + " " + G.roman(en.getValue()), Formatting.BLUE));
		}
	}

	private ItemStack display(MarketState.Order o) {
		Item item = Market.itemOf(o);
		if (item == null) return G.icon(Items.BARRIER, G.bold("Unknown item", Formatting.RED), List.of());
		ItemStack stack = item.getDefaultStack();
		int left = Math.max(1, o.total - o.filled);
		stack.setCount(Math.min(stack.getMaxCount(), left));
		if (!o.enchants.isEmpty()) G.glow(stack);

		List<Text> lore = new ArrayList<>();
		long leftCents = (long) Math.max(0, o.total - o.filled) * o.priceEach;
		if (mine) {
			lore.add(G.line("Progress: ", Formatting.GRAY, o.filled + " / " + o.total, Formatting.WHITE));
			lore.add(G.line("Pays: ", Formatting.GRAY, Money.format(o.priceEach) + " each", Formatting.GREEN));
			lore.add(G.line("Money held: ", Formatting.GRAY, Money.format(leftCents), Formatting.GOLD));
			enchantLines(lore, o);
			lore.add(G.line("Items waiting: ", Formatting.GRAY, Integer.toString(stashCount(o)), Formatting.AQUA));
			lore.add(Text.empty());
			lore.add(G.t("Left click: collect items", Formatting.YELLOW));
			lore.add(G.t("Right click: cancel and refund", Formatting.RED));
		} else {
			lore.add(G.line("Ordered by: ", Formatting.GRAY, o.ownerName, Formatting.WHITE));
			lore.add(G.line("Wanted: ", Formatting.GRAY, (o.total - o.filled) + " more (" + o.filled + "/" + o.total + ")", Formatting.WHITE));
			lore.add(G.line("Pays: ", Formatting.GRAY, Money.format(o.priceEach) + " each", Formatting.GREEN));
			lore.add(G.line("Total left: ", Formatting.GRAY, Money.format(leftCents), Formatting.GOLD));
			enchantLines(lore, o);
			lore.add(Text.empty());
			int have = Market.countMatching(player, o);
			if (have > 0) {
				lore.add(G.line("You have: ", Formatting.GRAY, have + " matching", Formatting.GREEN));
				lore.add(G.t("Click to deliver", Formatting.YELLOW));
			} else {
				lore.add(G.t("You have no matching items", Formatting.DARK_GRAY));
			}
		}
		return G.withLore(stack, lore);
	}

	private void render() {
		Inventory in = getInventory();
		G.fill(in);
		int start = page * PER_PAGE;
		for (int i = 0; i < PER_PAGE; i++) {
			in.setStack(i, ItemStack.EMPTY);
			int idx = start + i;
			if (idx < list.size()) in.setStack(i, display(list.get(idx)));
		}

		in.setStack(BACK_SLOT, G.icon(Items.ARROW, G.bold("Back", Formatting.RED), List.of(G.t("Return to the shop menu", Formatting.GRAY))));
		if (page > 0) {
			in.setStack(PREV_SLOT, G.icon(Items.SPECTRAL_ARROW, G.bold("Previous Page", Formatting.YELLOW),
					List.of(G.t("Page " + page + " of " + pages(), Formatting.GRAY))));
		}
		in.setStack(REFRESH_SLOT, G.icon(Items.CLOCK, G.bold("Refresh", Formatting.GREEN),
				List.of(G.line("Orders: ", Formatting.GRAY, Integer.toString(list.size()), Formatting.WHITE),
						G.line("Page: ", Formatting.GRAY, (page + 1) + " / " + pages(), Formatting.WHITE))));
		in.setStack(MINE_SLOT, mine
				? G.icon(Items.CHEST, G.bold("All Orders", Formatting.GOLD), List.of(G.t("Browse every open order", Formatting.GRAY)))
				: G.icon(Items.ENDER_CHEST, G.bold("Your Orders", Formatting.GOLD), List.of(G.t("Collect items and cancel orders", Formatting.GRAY))));
		in.setStack(NEW_SLOT, G.icon(Items.WRITABLE_BOOK, G.bold("New Order", Formatting.GREEN),
				List.of(G.t("Click to see how to place an order", Formatting.GRAY))));
		if (page < pages() - 1) {
			in.setStack(NEXT_SLOT, G.icon(Items.SPECTRAL_ARROW, G.bold("Next Page", Formatting.YELLOW),
					List.of(G.t("Page " + (page + 2) + " of " + pages(), Formatting.GRAY))));
		}
		in.setStack(HELP_SLOT, G.icon(Items.OAK_SIGN, G.bold("Search", Formatting.YELLOW),
				List.of(G.t("/order <item>  search orders", Formatting.GRAY))));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		if (slot < PER_PAGE) {
			int idx = page * PER_PAGE + slot;
			if (idx < list.size()) click(list.get(idx), button);
			return;
		}
		switch (slot) {
			case BACK_SLOT -> ShopMainGui.open(player);
			case PREV_SLOT -> {
				if (page > 0) {
					page--;
					render();
				}
			}
			case NEXT_SLOT -> {
				if (page < pages() - 1) {
					page++;
					render();
				}
			}
			case REFRESH_SLOT -> reload();
			case MINE_SLOT -> OrdersGui.open(player, null, !mine, 0);
			case NEW_SLOT -> {
				G.msg(player, G.t("Place an order with:", Formatting.YELLOW));
				G.msg(player, G.t("/order new <item> <amount> <price each>", Formatting.WHITE));
				G.msg(player, G.t("Example: /order new diamond_sword 1 50k  (then pick the enchantments)", Formatting.GRAY));
				player.closeHandledScreen();
			}
			default -> {
			}
		}
	}

	private void click(MarketState.Order o, int button) {
		if (mine) {
			if (button == 1) {
				long refund = Market.cancelOrder(player, o.id);
				if (refund < 0) {
					G.msg(player, G.t("Could not cancel that order.", Formatting.RED));
					G.fail(player);
				} else {
					G.msg(player, G.t("Order cancelled. Refunded " + Money.format(refund) + ".", Formatting.GREEN));
					G.success(player);
				}
			} else {
				int moved = Market.collect(player, o.id);
				if (moved > 0) {
					G.msg(player, G.t("Collected " + moved + " item" + (moved == 1 ? "" : "s") + ".", Formatting.GREEN));
					G.success(player);
				} else {
					G.msg(player, G.t("Nothing to collect (or your inventory is full).", Formatting.YELLOW));
					G.fail(player);
				}
			}
			reload();
			return;
		}

		int have = Market.countMatching(player, o);
		if (have <= 0) {
			G.msg(player, G.t("You don't have any matching items for that order.", Formatting.RED));
			G.fail(player);
			return;
		}
		long pay = (long) have * o.priceEach;
		List<Text> lore = new ArrayList<>();
		lore.add(G.line("Ordered by: ", Formatting.GRAY, o.ownerName, Formatting.WHITE));
		lore.add(G.line("You deliver: ", Formatting.GRAY, have + " item" + (have == 1 ? "" : "s"), Formatting.WHITE));
		lore.add(G.line("You earn: ", Formatting.GRAY, Money.format(pay), Formatting.GREEN));
		enchantLines(lore, o);
		List<Text> confirmLore = List.of(G.line("Earn ", Formatting.GRAY, Money.format(pay), Formatting.GREEN));

		final String q = query;
		final boolean m = mine;
		final int p = page;
		Item item = Market.itemOf(o);
		ItemStack preview = item == null ? new ItemStack(Items.BARRIER) : item.getDefaultStack();
		if (item != null) preview.setCount(Math.min(preview.getMaxCount(), have));
		ConfirmGui.open(player, G.bold("Fill Order", Formatting.GREEN), preview, lore, confirmLore, () -> {
			int delivered = Market.fill(player, o.id);
			if (delivered > 0) {
				G.msg(player, G.t("Delivered " + delivered + " item" + (delivered == 1 ? "" : "s") + " and earned "
						+ Money.format((long) delivered * o.priceEach) + ".", Formatting.GREEN));
				G.success(player);
			} else {
				G.msg(player, G.t("That order can't be filled right now.", Formatting.RED));
				G.fail(player);
			}
			OrdersGui.open(player, q, m, p);
		}, () -> OrdersGui.open(player, q, m, p));
	}
}

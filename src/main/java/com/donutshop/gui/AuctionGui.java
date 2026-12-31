package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.economy.Money;
import com.donutshop.market.Market;
import com.donutshop.market.MarketState;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/** /ah - the auction house. Also used for "Your Listings". */
public final class AuctionGui extends ChestGui {
	private static final int PER_PAGE = 45;
	private static final int BACK_SLOT = 45;
	private static final int PREV_SLOT = 47;
	private static final int SORT_SLOT = 48;
	private static final int MINE_SLOT = 49;
	private static final int REFRESH_SLOT = 50;
	private static final int NEXT_SLOT = 51;
	private static final int HELP_SLOT = 53;

	private final String query;
	private final boolean mine;
	private int sort;
	private int page;
	private List<MarketState.Auction> list = new ArrayList<>();

	private AuctionGui(int syncId, PlayerInventory inv, ServerPlayerEntity player, String query, boolean mine, int sort, int page) {
		super(syncId, inv, player);
		this.query = query;
		this.mine = mine;
		this.sort = sort;
		this.page = page;
		reload();
	}

	public static void open(ServerPlayerEntity player, String query, boolean mine, int sort, int page) {
		String title = mine ? "Your Listings"
				: (query == null || query.isBlank()) ? "Auction House" : "Auction: " + query;
		ChestGui.open(player, G.bold(title, Formatting.GOLD),
				(syncId, inv, p) -> new AuctionGui(syncId, inv, player, query, mine, sort, page));
	}

	private int pages() {
		return Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
	}

	private void reload() {
		MinecraftServer server = DonutShopMod.server();
		if (server != null) {
			list = Market.auctions(server, query, sort, mine ? player.getUuid() : null);
		}
		page = Math.max(0, Math.min(pages() - 1, page));
		render();
	}

	private void render() {
		Inventory in = getInventory();
		G.fill(in);
		int start = page * PER_PAGE;
		for (int i = 0; i < PER_PAGE; i++) {
			in.setStack(i, ItemStack.EMPTY);
			int idx = start + i;
			if (idx >= list.size()) continue;
			MarketState.Auction a = list.get(idx);
			List<Text> lore = new ArrayList<>();
			lore.add(G.line("Price: ", Formatting.GRAY, Money.format(a.price), Formatting.GREEN));
			if (a.stack.getCount() > 1) {
				lore.add(G.line("Each: ", Formatting.GRAY, Money.format(Math.round(a.price / (double) a.stack.getCount())), Formatting.DARK_GREEN));
			}
			lore.add(G.line("Seller: ", Formatting.GRAY, a.sellerName, Formatting.WHITE));
			lore.add(Text.empty());
			if (mine) {
				lore.add(G.t("Click to take it back", Formatting.YELLOW));
			} else {
				long tax = Market.tax(a.price);
				if (tax > 0) lore.add(G.line("Tax: ", Formatting.GRAY, "+" + Money.format(tax), Formatting.RED));
				lore.add(G.t("Click to buy", Formatting.YELLOW));
			}
			in.setStack(i, G.withLore(a.stack, lore));
		}

		in.setStack(BACK_SLOT, G.icon(Items.ARROW, G.bold("Back", Formatting.RED), List.of(G.t("Return to the shop menu", Formatting.GRAY))));
		if (page > 0) {
			in.setStack(PREV_SLOT, G.icon(Items.SPECTRAL_ARROW, G.bold("Previous Page", Formatting.YELLOW),
					List.of(G.t("Page " + page + " of " + pages(), Formatting.GRAY))));
		}
		in.setStack(SORT_SLOT, G.icon(Items.HOPPER, G.bold("Sort", Formatting.AQUA),
				List.of(G.line("Now: ", Formatting.GRAY, Market.SORT_NAMES[sort], Formatting.WHITE),
						G.t("Click to change", Formatting.YELLOW))));
		in.setStack(MINE_SLOT, mine
				? G.icon(Items.CHEST, G.bold("All Listings", Formatting.GOLD), List.of(G.t("Browse the auction house", Formatting.GRAY)))
				: G.icon(Items.ENDER_CHEST, G.bold("Your Listings", Formatting.GOLD), List.of(G.t("See and cancel your listings", Formatting.GRAY))));
		in.setStack(REFRESH_SLOT, G.icon(Items.CLOCK, G.bold("Refresh", Formatting.GREEN),
				List.of(G.line("Listings: ", Formatting.GRAY, Integer.toString(list.size()), Formatting.WHITE),
						G.line("Page: ", Formatting.GRAY, (page + 1) + " / " + pages(), Formatting.WHITE))));
		if (page < pages() - 1) {
			in.setStack(NEXT_SLOT, G.icon(Items.SPECTRAL_ARROW, G.bold("Next Page", Formatting.YELLOW),
					List.of(G.t("Page " + (page + 2) + " of " + pages(), Formatting.GRAY))));
		}
		in.setStack(HELP_SLOT, G.icon(Items.OAK_SIGN, G.bold("Search & Sell", Formatting.YELLOW),
				List.of(G.t("/ah <item>  search listings", Formatting.GRAY),
						G.t("/ah sell <price>  list your held item", Formatting.GRAY),
						G.t("Prices accept k / m / b, e.g. 850k", Formatting.DARK_GRAY))));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		if (slot < PER_PAGE) {
			int idx = page * PER_PAGE + slot;
			if (idx >= list.size()) return;
			click(list.get(idx));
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
			case SORT_SLOT -> {
				sort = (sort + 1) % Market.SORT_NAMES.length;
				page = 0;
				reload();
			}
			case MINE_SLOT -> AuctionGui.open(player, null, !mine, sort, 0);
			case REFRESH_SLOT -> reload();
			default -> {
			}
		}
	}

	private void click(MarketState.Auction a) {
		if (mine) {
			String err = Market.cancelListing(player, a.id);
			if (err != null) {
				G.msg(player, G.t(err, Formatting.RED));
				G.fail(player);
			} else {
				G.msg(player, G.t("Listing cancelled. The item was returned to you.", Formatting.GREEN));
				G.success(player);
			}
			reload();
			return;
		}

		long tax = Market.tax(a.price);
		long total = a.price + tax;
		List<Text> lore = new ArrayList<>();
		lore.add(G.line("Seller: ", Formatting.GRAY, a.sellerName, Formatting.WHITE));
		lore.add(G.line("Price: ", Formatting.GRAY, Money.format(a.price), Formatting.GREEN));
		if (tax > 0) lore.add(G.line("Tax: ", Formatting.GRAY, "+" + Money.format(tax), Formatting.RED));
		lore.add(G.line("Total: ", Formatting.GRAY, Money.format(total), Formatting.GOLD));
		List<Text> confirmLore = List.of(G.line("Pay ", Formatting.GRAY, Money.format(total), Formatting.GOLD));

		final String q = query;
		final boolean m = mine;
		final int s = sort;
		final int p = page;
		ConfirmGui.open(player, G.bold("Confirm Purchase", Formatting.GREEN), a.stack, lore, confirmLore, () -> {
			String err = Market.buy(player, a.id);
			if (err != null) {
				G.msg(player, G.t(err, Formatting.RED));
				G.fail(player);
			} else {
				G.msg(player, G.t("Bought " + a.stack.getCount() + "x " + a.stack.getName().getString()
						+ " for " + Money.format(total) + ".", Formatting.GREEN));
				G.success(player);
			}
			AuctionGui.open(player, q, m, s, p);
		}, () -> AuctionGui.open(player, q, m, s, p));
	}
}

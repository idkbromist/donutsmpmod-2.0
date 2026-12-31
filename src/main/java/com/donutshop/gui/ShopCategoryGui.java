package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.config.Category;
import com.donutshop.config.ShopConfig;
import com.donutshop.economy.Economy;
import com.donutshop.economy.Money;
import com.donutshop.shop.ItemLore;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/** One page of a shop category: 45 items + a navigation row. */
public final class ShopCategoryGui extends ChestGui {
	private static final int PER_PAGE = 45;
	private static final int BACK_SLOT = 45;
	private static final int PREV_SLOT = 47;
	private static final int INFO_SLOT = 49;
	private static final int NEXT_SLOT = 51;
	private static final int SELL_SLOT = 53;

	private final Category category;
	private final List<ShopConfig.Listing> listing;
	private final int page;
	private final int pages;

	private ShopCategoryGui(int syncId, PlayerInventory inv, ServerPlayerEntity player, Category category, int page) {
		super(syncId, inv, player);
		this.category = category;
		this.listing = ShopConfig.get().listing(category);
		this.pages = Math.max(1, (listing.size() + PER_PAGE - 1) / PER_PAGE);
		this.page = Math.max(0, Math.min(pages - 1, page));
		render();
	}

	public static void open(ServerPlayerEntity player, Category category, int page) {
		ChestGui.open(player, G.bold(category.display, category.color),
				(syncId, inv, p) -> new ShopCategoryGui(syncId, inv, player, category, page));
	}

	private void render() {
		Inventory in = getInventory();
		G.fill(in);

		int start = page * PER_PAGE;
		for (int i = 0; i < PER_PAGE; i++) {
			int idx = start + i;
			if (idx >= listing.size()) break;
			ShopConfig.Listing l = listing.get(idx);
			ItemStack stack = l.item().getDefaultStack();
			List<Text> lore = new ArrayList<>(ItemLore.build(l.item(), l.entry(), l.key()));
			lore.add(Text.empty());
			lore.add(G.t("Click to purchase", Formatting.YELLOW));
			stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
			in.setStack(i, stack);
		}

		in.setStack(BACK_SLOT, G.icon(Items.ARROW, G.bold("Back", Formatting.RED), List.of(G.t("Return to categories", Formatting.GRAY))));
		if (page > 0) {
			in.setStack(PREV_SLOT, G.icon(Items.SPECTRAL_ARROW, G.bold("Previous Page", Formatting.YELLOW),
					List.of(G.t("Page " + page + " of " + pages, Formatting.GRAY))));
		}
		if (page < pages - 1) {
			in.setStack(NEXT_SLOT, G.icon(Items.SPECTRAL_ARROW, G.bold("Next Page", Formatting.YELLOW),
					List.of(G.t("Page " + (page + 2) + " of " + pages, Formatting.GRAY))));
		}
		long bal = Economy.balance(DonutShopMod.server(), player.getUuid());
		in.setStack(INFO_SLOT, G.icon(Items.GOLD_INGOT, G.bold(category.display, category.color),
				List.of(G.t("Page " + (page + 1) + " of " + pages, Formatting.GRAY),
						G.line("Balance: ", Formatting.GRAY, Money.format(bal), Formatting.GREEN))));
		in.setStack(SELL_SLOT, G.icon(Items.HOPPER, G.bold("Sell Items", Formatting.RED),
				List.of(G.t("Open the sell menu", Formatting.GRAY))));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		if (slot < PER_PAGE) {
			int idx = page * PER_PAGE + slot;
			if (idx < listing.size()) {
				ShopConfig.Listing l = listing.get(idx);
				PurchaseGui.open(player, l.item(), l.key(), 1, category, page);
			}
			return;
		}
		switch (slot) {
			case BACK_SLOT -> ShopMainGui.open(player);
			case PREV_SLOT -> {
				if (page > 0) ShopCategoryGui.open(player, category, page - 1);
			}
			case NEXT_SLOT -> {
				if (page < pages - 1) ShopCategoryGui.open(player, category, page + 1);
			}
			case SELL_SLOT -> SellGui.open(player);
			default -> {
			}
		}
	}
}

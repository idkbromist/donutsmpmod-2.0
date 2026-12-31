package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.config.Category;
import com.donutshop.config.ShopConfig;
import com.donutshop.economy.Economy;
import com.donutshop.economy.Money;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** /shop - Donut SMP style category menu: gray glass border, category icons, quick links. */
public final class ShopMainGui extends ChestGui {
	private static final int BALANCE_SLOT = 4;
	private static final int CLOSE_SLOT = 45;
	private static final int AUCTION_SLOT = 47;
	private static final int SELL_SLOT = 49;
	private static final int ORDERS_SLOT = 51;

	private ShopMainGui(int syncId, PlayerInventory inv, ServerPlayerEntity player) {
		super(syncId, inv, player);
		render();
	}

	public static void open(ServerPlayerEntity player) {
		ChestGui.open(player, G.bold("Shop", Formatting.GOLD),
				(syncId, inv, p) -> new ShopMainGui(syncId, inv, player));
	}

	private void render() {
		Inventory in = getInventory();
		G.fillBorder(in);
		ShopConfig cfg = ShopConfig.get();

		long bal = Economy.balance(DonutShopMod.server(), player.getUuid());
		in.setStack(BALANCE_SLOT, G.icon(Items.GOLD_INGOT, G.bold("Balance", Formatting.GOLD),
				List.of(G.t(Money.format(bal), Formatting.GREEN), G.t(Money.exact(bal), Formatting.DARK_GRAY))));

		for (Category c : Category.values()) {
			int count = cfg.listing(c).size();
			in.setStack(c.slot, G.icon(c.icon, G.bold(c.display, c.color),
					List.of(G.t(count + " items", Formatting.GRAY),
							Text.empty(),
							G.t("Click to browse", Formatting.YELLOW))));
		}

		in.setStack(CLOSE_SLOT, G.icon(Items.BARRIER, G.bold("Close", Formatting.RED), List.of()));
		in.setStack(AUCTION_SLOT, G.icon(Items.GOLD_BLOCK, G.bold("Auction House", Formatting.GOLD),
				List.of(G.t("Buy items other players listed", Formatting.GRAY), G.t("/ah", Formatting.DARK_GRAY))));
		in.setStack(SELL_SLOT, G.icon(Items.HOPPER, G.bold("Sell Items", Formatting.RED),
				List.of(G.t("Sell items to the server", Formatting.GRAY), G.t("/sell", Formatting.DARK_GRAY))));
		in.setStack(ORDERS_SLOT, G.icon(Items.WRITABLE_BOOK, G.bold("Orders", Formatting.AQUA),
				List.of(G.t("Fill buy orders for money", Formatting.GRAY), G.t("/orders", Formatting.DARK_GRAY))));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		for (Category c : Category.values()) {
			if (c.slot == slot) {
				ShopCategoryGui.open(player, c, 0);
				return;
			}
		}
		switch (slot) {
			case AUCTION_SLOT -> AuctionGui.open(player, null, false, 0, 0);
			case SELL_SLOT -> SellGui.open(player);
			case ORDERS_SLOT -> OrdersGui.open(player, null, false, 0);
			case CLOSE_SLOT -> player.closeHandledScreen();
			default -> {
			}
		}
	}
}

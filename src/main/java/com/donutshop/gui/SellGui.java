package com.donutshop.gui;

import com.donutshop.DonutShopMod;
import com.donutshop.config.ShopConfig;
import com.donutshop.economy.Economy;
import com.donutshop.economy.Money;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/**
 * /sell - the top 45 slots accept items, the bottom row holds buttons. The Confirm button
 * shows the live payout. Unsellable items are always handed back, never destroyed.
 */
public final class SellGui extends GenericContainerScreenHandler {
	private static final int ITEM_SLOTS = 45;
	private static final int BACK_SLOT = 45;
	private static final int CONFIRM_SLOT = 49;
	private static final int INFO_SLOT = 53;

	private final ServerPlayerEntity player;

	private SellGui(int syncId, PlayerInventory playerInventory, ServerPlayerEntity player) {
		super(ScreenHandlerType.GENERIC_9X6, syncId, playerInventory, new SimpleInventory(54), 6);
		this.player = player;
		Inventory in = getInventory();
		for (int i = ITEM_SLOTS; i < 54; i++) in.setStack(i, G.filler());
		in.setStack(BACK_SLOT, G.icon(Items.ARROW, G.bold("Back to Shop", Formatting.RED),
				List.of(G.t("Items you placed are returned", Formatting.GRAY))));
		in.setStack(INFO_SLOT, G.icon(Items.OAK_SIGN, G.bold("How it works", Formatting.YELLOW),
				List.of(G.t("Put items in the top slots.", Formatting.GRAY),
						G.t("Click Confirm to sell them.", Formatting.GRAY),
						G.t("Unsellable items are returned.", Formatting.GRAY))));
		refresh();
	}

	public static void open(ServerPlayerEntity player) {
		player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
				(syncId, inv, p) -> new SellGui(syncId, inv, player),
				G.bold("Sell Items", Formatting.RED)));
	}

	// ------------------------------------------------------------------ pricing

	/** Payout for a stack in cents, or 0 if it can't be sold. */
	private static long valueOf(ItemStack stack) {
		if (stack.isEmpty()) return 0;
		ShopConfig cfg = ShopConfig.get();
		String key = Registries.ITEM.getId(stack.getItem()).toString();
		if (!cfg.isSellable(key)) return 0;

		// Never destroy contents of shulker boxes, bundles, etc.
		ContainerComponent container = stack.get(DataComponentTypes.CONTAINER);
		if (container != null && container.iterateNonEmpty().iterator().hasNext()) return 0;
		BundleContentsComponent bundle = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
		if (bundle != null && !bundle.isEmpty()) return 0;

		double perItem = Money.toCents(cfg.entry(key).sell);
		double factor = 1.0;
		if (cfg.scaleSellByDurability && stack.isDamageable() && stack.getMaxDamage() > 0) {
			factor = Math.max(0.0, (stack.getMaxDamage() - stack.getDamage()) / (double) stack.getMaxDamage());
		}
		return Math.round(perItem * stack.getCount() * factor);
	}

	private void refresh() {
		Inventory in = getInventory();
		long total = 0;
		int sellableItems = 0;
		int returned = 0;
		for (int i = 0; i < ITEM_SLOTS; i++) {
			ItemStack s = in.getStack(i);
			if (s.isEmpty()) continue;
			long v = valueOf(s);
			if (v > 0) {
				total += v;
				sellableItems += s.getCount();
			} else {
				returned += s.getCount();
			}
		}

		if (total > 0) {
			List<Text> lore = new java.util.ArrayList<>();
			lore.add(G.line("Items to sell: ", Formatting.GRAY, Integer.toString(sellableItems), Formatting.WHITE));
			if (returned > 0) {
				lore.add(G.line("Unsellable (returned): ", Formatting.GRAY, Integer.toString(returned), Formatting.RED));
			}
			lore.add(Text.empty());
			lore.add(G.t("Click to confirm", Formatting.YELLOW));
			in.setStack(CONFIRM_SLOT, G.icon(Items.LIME_CONCRETE,
					G.bold("Confirm: " + Money.format(total), Formatting.GREEN), lore));
		} else {
			List<Text> lore = new java.util.ArrayList<>();
			lore.add(G.t(returned > 0 ? "None of these items can be sold." : "Place items in the slots above.", Formatting.GRAY));
			in.setStack(CONFIRM_SLOT, G.icon(Items.GRAY_CONCRETE, G.bold("Nothing to sell", Formatting.RED), lore));
		}
	}

	private void confirm() {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return;
		Inventory in = getInventory();
		long total = 0;
		int sold = 0;
		int returned = 0;

		for (int i = 0; i < ITEM_SLOTS; i++) {
			ItemStack s = in.getStack(i);
			if (s.isEmpty()) continue;
			long v = valueOf(s);
			in.setStack(i, ItemStack.EMPTY);
			if (v > 0) {
				total += v;
				sold += s.getCount();
			} else {
				returned += s.getCount();
				player.getInventory().offerOrDrop(s); // safe return of unsellable items
			}
		}

		if (sold == 0) {
			refresh();
			G.fail(player);
			if (returned > 0) G.msg(player, G.t("Nothing could be sold - items were returned to you.", Formatting.RED));
			return;
		}

		Economy.add(server, player.getUuid(), total);
		G.msg(player, G.t("Sold " + sold + " item" + (sold == 1 ? "" : "s") + " for " + Money.format(total) + ".", Formatting.GREEN));
		if (returned > 0) {
			G.msg(player, G.t(returned + " unsellable item" + (returned == 1 ? " was" : "s were") + " returned to you.", Formatting.YELLOW));
		}
		G.success(player);
		player.closeHandledScreen();
	}

	// ------------------------------------------------------------------ click handling

	@Override
	public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity clicker) {
		boolean controlRow = slotIndex >= ITEM_SLOTS && slotIndex < 54;
		if (controlRow) {
			if (actionType == SlotActionType.PICKUP) {
				if (slotIndex == CONFIRM_SLOT) {
					confirm();
				} else if (slotIndex == BACK_SLOT) {
					ShopMainGui.open(player);
				}
			}
		} else if (actionType == SlotActionType.PICKUP_ALL || actionType == SlotActionType.QUICK_CRAFT) {
			// Double-click gathering and drag-splitting could pull from / push into the button row.
		} else {
			super.onSlotClick(slotIndex, button, actionType, clicker);
		}

		if (clicker.currentScreenHandler == this) {
			refresh();
			syncState();
		}
	}

	@Override
	public net.minecraft.item.ItemStack quickMove(PlayerEntity p, int slotIndex) {
		Slot slot = this.slots.get(slotIndex);
		if (slot == null || !slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack();
		ItemStack original = stack.copy();

		if (slotIndex < 54) {
			if (slotIndex >= ITEM_SLOTS) return ItemStack.EMPTY; // button row
			if (!this.insertItem(stack, 54, this.slots.size(), true)) return ItemStack.EMPTY;
		} else {
			if (!this.insertItem(stack, 0, ITEM_SLOTS, false)) return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setStack(ItemStack.EMPTY);
		} else {
			slot.markDirty();
		}
		return original;
	}

	@Override
	public void onClosed(PlayerEntity p) {
		super.onClosed(p); // returns the cursor stack
		Inventory in = getInventory();
		for (int i = 0; i < ITEM_SLOTS; i++) {
			ItemStack s = in.getStack(i);
			if (!s.isEmpty()) {
				p.getInventory().offerOrDrop(s);
				in.setStack(i, ItemStack.EMPTY);
			}
		}
	}

	@Override
	public boolean canUse(PlayerEntity p) {
		return true;
	}
}

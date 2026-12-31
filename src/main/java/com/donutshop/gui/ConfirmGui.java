package com.donutshop.gui;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Generic green/red confirmation screen. */
public final class ConfirmGui extends ChestGui {
	private static final int PREVIEW_SLOT = 13;
	private static final int CONFIRM_SLOT = 29;
	private static final int CANCEL_SLOT = 33;

	private final ItemStack preview;
	private final List<Text> lore;
	private final List<Text> confirmLore;
	private final Runnable onConfirm;
	private final Runnable onCancel;

	private ConfirmGui(int syncId, PlayerInventory inv, ServerPlayerEntity player, ItemStack preview, List<Text> lore,
					   List<Text> confirmLore, Runnable onConfirm, Runnable onCancel) {
		super(syncId, inv, player);
		this.preview = preview;
		this.lore = lore;
		this.confirmLore = confirmLore;
		this.onConfirm = onConfirm;
		this.onCancel = onCancel;
		render();
	}

	public static void open(ServerPlayerEntity player, Text title, ItemStack preview, List<Text> lore,
							List<Text> confirmLore, Runnable onConfirm, Runnable onCancel) {
		ChestGui.open(player, title,
				(syncId, inv, p) -> new ConfirmGui(syncId, inv, player, preview, lore, confirmLore, onConfirm, onCancel));
	}

	private void render() {
		Inventory in = getInventory();
		G.fillBorder(in);
		in.setStack(PREVIEW_SLOT, G.withLore(preview, lore));
		in.setStack(CONFIRM_SLOT, G.icon(Items.LIME_CONCRETE, G.bold("Confirm", Formatting.GREEN), confirmLore));
		in.setStack(CANCEL_SLOT, G.icon(Items.RED_CONCRETE, G.bold("Cancel", Formatting.RED), List.of()));
	}

	@Override
	protected void onTopClick(int slot, int button, SlotActionType type) {
		if (slot == CONFIRM_SLOT) {
			onConfirm.run();
		} else if (slot == CANCEL_SLOT) {
			onCancel.run();
		}
	}
}

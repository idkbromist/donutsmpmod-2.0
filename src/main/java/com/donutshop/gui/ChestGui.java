package com.donutshop.gui;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.screen.ScreenHandlerFactory;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * A read-only 54-slot chest GUI built on the vanilla GenericContainerScreenHandler, so
 * unmodded clients can use it. Players can never take or place items; clicks on the top
 * inventory are routed to {@link #onTopClick}.
 */
public abstract class ChestGui extends GenericContainerScreenHandler {
	protected final ServerPlayerEntity player;

	protected ChestGui(int syncId, PlayerInventory playerInventory, ServerPlayerEntity player) {
		super(ScreenHandlerType.GENERIC_9X6, syncId, playerInventory, new SimpleInventory(54), 6);
		this.player = player;
	}

	protected abstract void onTopClick(int slot, int button, SlotActionType type);

	public static void open(ServerPlayerEntity player, Text title, ScreenHandlerFactory factory) {
		NamedScreenHandlerFactory named = new SimpleNamedScreenHandlerFactory(factory, title);
		player.openHandledScreen(named);
	}

	@Override
	public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity clicker) {
		if (slotIndex >= 0 && slotIndex < 54
				&& (actionType == SlotActionType.PICKUP || actionType == SlotActionType.QUICK_MOVE)) {
			onTopClick(slotIndex, button, actionType);
		}
		// Everything else (player inventory clicks, drags, swaps, throws) is ignored.
		// If a click opened another screen, don't resync this (now closed) handler.
		if (clicker.currentScreenHandler == this) {
			syncState();
		}
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		return true;
	}
}

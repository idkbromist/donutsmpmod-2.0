package com.donutshop.gui;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Locale;

/** Small helpers for building GUI item stacks and text. */
public final class G {
	private G() {}

	public static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	/** Non-italic coloured text (lore/names are italic by default in vanilla). */
	public static MutableText t(String s, Formatting color) {
		return Text.literal(s).setStyle(Style.EMPTY.withColor(color).withItalic(false));
	}

	public static MutableText bold(String s, Formatting color) {
		return Text.literal(s).setStyle(Style.EMPTY.withColor(color).withItalic(false).withBold(true));
	}

	/** "label" in one colour followed by "value" in another. */
	public static MutableText line(String label, Formatting labelColor, String value, Formatting valueColor) {
		return t(label, labelColor).append(t(value, valueColor));
	}

	public static ItemStack icon(Item item, Text name, List<Text> lore) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponentTypes.CUSTOM_NAME, name);
		if (lore != null && !lore.isEmpty()) stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
		return stack;
	}

	public static ItemStack glow(ItemStack stack) {
		stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}

	public static ItemStack filler() {
		ItemStack stack = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
		stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(" "));
		return stack;
	}

	public static void fill(Inventory inv) {
		for (int i = 0; i < inv.size(); i++) inv.setStack(i, filler());
	}

	/** Donut SMP look: gray glass border, empty inside. */
	public static void fillBorder(Inventory inv) {
		for (int i = 0; i < inv.size(); i++) {
			int row = i / 9;
			int col = i % 9;
			boolean border = row == 0 || row == inv.size() / 9 - 1 || col == 0 || col == 8;
			inv.setStack(i, border ? filler() : ItemStack.EMPTY);
		}
	}

	/** Copy of a stack with the given lore (replaces existing lore). */
	public static ItemStack withLore(ItemStack base, List<Text> lore) {
		ItemStack copy = base.copy();
		copy.set(DataComponentTypes.LORE, new LoreComponent(lore));
		return copy;
	}

	public static String roman(int level) {
		return level >= 0 && level < ROMAN.length ? ROMAN[level] : Integer.toString(level);
	}

	/** "minecraft:fire_aspect" -> "Fire Aspect" */
	public static String pretty(String id) {
		String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
		StringBuilder sb = new StringBuilder();
		for (String part : path.split("_")) {
			if (part.isEmpty()) continue;
			if (sb.length() > 0) sb.append(' ');
			sb.append(part.substring(0, 1).toUpperCase(Locale.ROOT)).append(part.substring(1));
		}
		return sb.toString();
	}

	public static void success(PlayerEntity player) {
		player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.2f);
	}

	public static void fail(PlayerEntity player) {
		player.playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
	}

	public static void msg(PlayerEntity player, Text text) {
		player.sendMessage(Text.literal("[Shop] ").formatted(Formatting.GOLD).append(text), false);
	}
}

package com.donutshop.market;

import com.donutshop.DonutShopMod;
import com.donutshop.config.ItemCatalog;
import com.donutshop.config.ShopConfig;
import com.donutshop.economy.Economy;
import com.donutshop.economy.Money;
import com.donutshop.gui.G;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Game logic for the auction house (/ah) and buy orders (/order). All amounts are cents. */
public final class Market {
	private Market() {}

	public static final int MAX_LISTINGS_PER_PLAYER = 27;
	public static final int MAX_ORDERS_PER_PLAYER = 10;

	public static MarketState state(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(MarketState.TYPE);
	}

	public static long tax(long cents) {
		return Math.round(cents * ShopConfig.get().taxPercent / 100.0);
	}

	private static void tell(ServerPlayerEntity p, String text, Formatting color) {
		G.msg(p, G.t(text, color));
	}

	private static void notifyOnline(MinecraftServer server, String uuid, String text) {
		try {
			ServerPlayerEntity p = server.getPlayerManager().getPlayer(UUID.fromString(uuid));
			if (p != null) tell(p, text, Formatting.GREEN);
		} catch (IllegalArgumentException ignored) {
		}
	}

	// ------------------------------------------------------------------ helpers

	private static boolean fits(PlayerInventory inv, ItemStack incoming) {
		List<ItemStack> sim = new ArrayList<>();
		for (ItemStack s : inv.getMainStacks()) sim.add(s.copy());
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
		return rem.isEmpty();
	}

	public static boolean matchesQuery(ItemStack stack, String query) {
		if (query == null || query.isBlank()) return true;
		String q = query.trim().toLowerCase(Locale.ROOT);
		String id = Registries.ITEM.getId(stack.getItem()).getPath().replace('_', ' ');
		String name = stack.getName().getString().toLowerCase(Locale.ROOT);
		return id.contains(q) || name.contains(q) || id.replace(" ", "").contains(q.replace(" ", ""));
	}

	// ------------------------------------------------------------------ auction house

	public static final String[] SORT_NAMES = {"Newest first", "Price: low to high", "Price: high to low"};

	public static List<MarketState.Auction> auctions(MinecraftServer server, String query, int sort, UUID onlySeller) {
		List<MarketState.Auction> out = new ArrayList<>();
		for (MarketState.Auction a : state(server).auctions) {
			if (onlySeller != null && !a.seller.equals(onlySeller.toString())) continue;
			if (!matchesQuery(a.stack, query)) continue;
			out.add(a);
		}
		Comparator<MarketState.Auction> byUnit =
				Comparator.comparingDouble(a -> a.price / (double) Math.max(1, a.stack.getCount()));
		switch (sort) {
			case 1 -> out.sort(byUnit);
			case 2 -> out.sort(byUnit.reversed());
			default -> out.sort(Comparator.comparingLong((MarketState.Auction a) -> a.time).reversed());
		}
		return out;
	}

	/** Lists the item in the player's main hand. Returns an error message, or null on success. */
	public static String list(ServerPlayerEntity p, long priceCents) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return "Server not ready.";
		ItemStack hand = p.getMainHandStack();
		if (hand.isEmpty()) return "Hold the item you want to sell in your main hand.";
		Identifier id = Registries.ITEM.getId(hand.getItem());
		if (ItemCatalog.isHardBlacklisted(id)) return "That item can't be sold on the auction house.";
		MarketState st = state(server);
		int mine = 0;
		for (MarketState.Auction a : st.auctions) {
			if (a.seller.equals(p.getUuid().toString())) mine++;
		}
		if (mine >= MAX_LISTINGS_PER_PLAYER) return "You can have at most " + MAX_LISTINGS_PER_PLAYER + " listings.";

		ItemStack copy = hand.copy();
		p.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		st.auctions.add(new MarketState.Auction(UUID.randomUUID().toString(), p.getUuid().toString(),
				p.getName().getString(), copy, priceCents, System.currentTimeMillis()));
		st.markDirty();
		return null;
	}

	private static MarketState.Auction findAuction(MarketState st, String id) {
		for (MarketState.Auction a : st.auctions) {
			if (a.id.equals(id)) return a;
		}
		return null;
	}

	/** Buys a listing. Returns an error message, or null on success. */
	public static String buy(ServerPlayerEntity buyer, String auctionId) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return "Server not ready.";
		MarketState st = state(server);
		MarketState.Auction a = findAuction(st, auctionId);
		if (a == null) return "That listing is no longer available.";
		if (a.seller.equals(buyer.getUuid().toString())) return "You can't buy your own listing (use Your Listings to take it back).";
		long total = a.price + tax(a.price);
		if (!fits(buyer.getInventory(), a.stack)) return "Not enough inventory space.";
		if (!Economy.take(server, buyer.getUuid(), total)) return "You need " + Money.format(total) + " to buy this.";

		st.auctions.remove(a);
		st.markDirty();
		buyer.getInventory().offerOrDrop(a.stack.copy());
		try {
			Economy.add(server, UUID.fromString(a.seller), a.price);
		} catch (IllegalArgumentException ignored) {
		}
		notifyOnline(server, a.seller, buyer.getName().getString() + " bought your " + a.stack.getCount() + "x "
				+ a.stack.getName().getString() + " for " + Money.format(a.price) + ".");
		return null;
	}

	/** Takes back your own listing. Returns an error message, or null on success. */
	public static String cancelListing(ServerPlayerEntity p, String auctionId) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return "Server not ready.";
		MarketState st = state(server);
		MarketState.Auction a = findAuction(st, auctionId);
		if (a == null) return "That listing is no longer available.";
		if (!a.seller.equals(p.getUuid().toString())) return "That isn't your listing.";
		st.auctions.remove(a);
		st.markDirty();
		p.getInventory().offerOrDrop(a.stack.copy());
		return null;
	}

	// ------------------------------------------------------------------ orders

	public static List<MarketState.Order> orders(MinecraftServer server, String query, UUID onlyOwner) {
		List<MarketState.Order> out = new ArrayList<>();
		for (MarketState.Order o : state(server).orders) {
			if (onlyOwner != null) {
				if (!o.owner.equals(onlyOwner.toString())) continue;
			} else if (o.filled >= o.total) {
				continue; // finished orders only show up in "Your Orders"
			}
			if (query != null && !query.isBlank()) {
				Item item = itemOf(o);
				if (item == null || !matchesQuery(item.getDefaultStack(), query)) continue;
			}
			out.add(o);
		}
		out.sort(Comparator.comparingLong((MarketState.Order o) -> o.priceEach).reversed());
		return out;
	}

	public static Item itemOf(MarketState.Order o) {
		Identifier id = Identifier.tryParse(o.item);
		if (id == null) return null;
		return Registries.ITEM.getOptionalValue(id).orElse(null);
	}

	public static MarketState.Order findOrder(MinecraftServer server, String id) {
		for (MarketState.Order o : state(server).orders) {
			if (o.id.equals(id)) return o;
		}
		return null;
	}

	public static boolean matches(MinecraftServer server, ItemStack s, Item item, Map<String, Integer> enchants) {
		if (s.isEmpty() || !s.isOf(item)) return false;
		// Don't accept nearly-broken gear.
		if (s.isDamageable() && s.getDamage() * 2 > s.getMaxDamage()) return false;
		if (!enchants.isEmpty()) {
			Registry<Enchantment> reg = server.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
			for (Map.Entry<String, Integer> e : enchants.entrySet()) {
				Identifier id = Identifier.tryParse(e.getKey());
				if (id == null) return false;
				Optional<? extends RegistryEntry<Enchantment>> opt = reg.getEntry(id);
				if (opt.isEmpty()) return false;
				if (EnchantmentHelper.getLevel(opt.get(), s) < e.getValue()) return false;
			}
		}
		return true;
	}

	/** How many matching items this player is carrying for the order (capped at what's still needed). */
	public static int countMatching(ServerPlayerEntity p, MarketState.Order o) {
		MinecraftServer server = DonutShopMod.server();
		Item item = itemOf(o);
		if (server == null || item == null) return 0;
		int need = o.total - o.filled;
		int have = 0;
		PlayerInventory inv = p.getInventory();
		for (int i = 0; i < 36; i++) {
			ItemStack s = inv.getStack(i);
			if (matches(server, s, item, o.enchants)) have += s.getCount();
		}
		return Math.min(have, need);
	}

	/** Creates an order and holds the money. Returns an error message, or null on success. */
	public static String createOrder(ServerPlayerEntity p, Item item, Map<String, Integer> enchants, int qty, long priceEach) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return "Server not ready.";
		Identifier id = Registries.ITEM.getId(item);
		if (ItemCatalog.isHardBlacklisted(id)) return "That item can't be ordered.";
		if (qty < 1 || priceEach < 1) return "Invalid amount or price.";
		if (priceEach > 1_000_000_000_000L / qty) return "That order is too large.";
		MarketState st = state(server);
		int mine = 0;
		for (MarketState.Order o : st.orders) {
			if (o.owner.equals(p.getUuid().toString())) mine++;
		}
		if (mine >= MAX_ORDERS_PER_PLAYER) return "You can have at most " + MAX_ORDERS_PER_PLAYER + " orders.";

		long total = priceEach * qty;
		long cost = total + tax(total);
		if (!Economy.take(server, p.getUuid(), cost)) return "You need " + Money.format(cost) + " to place this order.";

		st.orders.add(new MarketState.Order(UUID.randomUUID().toString(), p.getUuid().toString(),
				p.getName().getString(), id.toString(), enchants, qty, 0, priceEach, List.of(), System.currentTimeMillis()));
		st.markDirty();
		return null;
	}

	private static void addToStash(List<ItemStack> stash, ItemStack add) {
		for (ItemStack s : stash) {
			if (s.getCount() < s.getMaxCount() && ItemStack.areItemsAndComponentsEqual(s, add)) {
				int move = Math.min(add.getCount(), s.getMaxCount() - s.getCount());
				s.increment(move);
				add.decrement(move);
				if (add.isEmpty()) return;
			}
		}
		if (!add.isEmpty()) stash.add(add);
	}

	/** Delivers matching items from the player's inventory. Returns items delivered, or -1 if the order is gone, -2 if it's yours. */
	public static int fill(ServerPlayerEntity p, String orderId) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return -1;
		MarketState st = state(server);
		MarketState.Order o = findOrder(server, orderId);
		Item item = o == null ? null : itemOf(o);
		if (o == null || item == null || o.filled >= o.total) return -1;
		if (o.owner.equals(p.getUuid().toString())) return -2;

		int remaining = o.total - o.filled;
		int delivered = 0;
		PlayerInventory inv = p.getInventory();
		for (int i = 0; i < 36 && remaining > 0; i++) {
			ItemStack s = inv.getStack(i);
			if (!matches(server, s, item, o.enchants)) continue;
			int take = Math.min(remaining, s.getCount());
			addToStash(o.stash, s.copyWithCount(take));
			s.decrement(take);
			if (s.isEmpty()) inv.setStack(i, ItemStack.EMPTY);
			remaining -= take;
			delivered += take;
		}
		if (delivered > 0) {
			o.filled += delivered;
			long pay = delivered * o.priceEach;
			Economy.add(server, p.getUuid(), pay);
			st.markDirty();
			notifyOnline(server, o.owner, p.getName().getString() + " delivered " + delivered + "x "
					+ item.getName().getString() + " to your order.");
		}
		return delivered;
	}

	/** Moves delivered items into the owner's inventory. Returns how many items were moved. */
	public static int collect(ServerPlayerEntity p, String orderId) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return 0;
		MarketState st = state(server);
		MarketState.Order o = findOrder(server, orderId);
		if (o == null || !o.owner.equals(p.getUuid().toString())) return 0;

		int moved = 0;
		Iterator<ItemStack> it = o.stash.iterator();
		while (it.hasNext()) {
			ItemStack s = it.next();
			ItemStack copy = s.copy();
			p.getInventory().insertStack(copy);
			moved += s.getCount() - copy.getCount();
			if (copy.isEmpty()) {
				it.remove();
			} else {
				s.setCount(copy.getCount());
				break; // inventory is full
			}
		}
		if (o.stash.isEmpty() && o.filled >= o.total) st.orders.remove(o);
		st.markDirty();
		return moved;
	}

	/** Cancels an order and refunds the unfilled part. Returns the refund in cents, or -1 on error. */
	public static long cancelOrder(ServerPlayerEntity p, String orderId) {
		MinecraftServer server = DonutShopMod.server();
		if (server == null) return -1;
		MarketState st = state(server);
		MarketState.Order o = findOrder(server, orderId);
		if (o == null || !o.owner.equals(p.getUuid().toString())) return -1;
		long refund = (long) (o.total - o.filled) * o.priceEach;
		if (refund > 0) Economy.add(server, p.getUuid(), refund);
		o.total = o.filled; // closed; delivered items stay collectable
		if (o.stash.isEmpty()) st.orders.remove(o);
		st.markDirty();
		return refund;
	}
}

package com.donutshop.market;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Auction house listings and buy orders, saved with the world. */
public class MarketState extends PersistentState {

	/** One /ah listing. */
	public static final class Auction {
		public final String id;
		public final String seller;
		public final String sellerName;
		public final ItemStack stack;
		public final long price; // cents, for the whole stack
		public final long time;

		public Auction(String id, String seller, String sellerName, ItemStack stack, long price, long time) {
			this.id = id;
			this.seller = seller;
			this.sellerName = sellerName;
			this.stack = stack;
			this.price = price;
			this.time = time;
		}
	}

	/** One /order buy order. Money for the unfilled part is held in escrow. */
	public static final class Order {
		public final String id;
		public final String owner;
		public final String ownerName;
		public final String item; // registry id
		public final Map<String, Integer> enchants;
		public int total;
		public int filled;
		public final long priceEach; // cents
		public final List<ItemStack> stash; // delivered items waiting for the owner
		public final long time;

		public Order(String id, String owner, String ownerName, String item, Map<String, Integer> enchants,
					 int total, int filled, long priceEach, List<ItemStack> stash, long time) {
			this.id = id;
			this.owner = owner;
			this.ownerName = ownerName;
			this.item = item;
			this.enchants = new LinkedHashMap<>(enchants);
			this.total = total;
			this.filled = filled;
			this.priceEach = priceEach;
			this.stash = new ArrayList<>(stash);
			this.time = time;
		}
	}

	private static final Codec<Auction> AUCTION_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("id").forGetter(a -> a.id),
			Codec.STRING.fieldOf("seller").forGetter(a -> a.seller),
			Codec.STRING.fieldOf("sellerName").forGetter(a -> a.sellerName),
			ItemStack.CODEC.fieldOf("item").forGetter(a -> a.stack),
			Codec.LONG.fieldOf("price").forGetter(a -> a.price),
			Codec.LONG.fieldOf("time").forGetter(a -> a.time)
	).apply(i, Auction::new));

	private static final Codec<Order> ORDER_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("id").forGetter(o -> o.id),
			Codec.STRING.fieldOf("owner").forGetter(o -> o.owner),
			Codec.STRING.fieldOf("ownerName").forGetter(o -> o.ownerName),
			Codec.STRING.fieldOf("item").forGetter(o -> o.item),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("enchants", Map.of()).forGetter(o -> o.enchants),
			Codec.INT.fieldOf("total").forGetter(o -> o.total),
			Codec.INT.fieldOf("filled").forGetter(o -> o.filled),
			Codec.LONG.fieldOf("priceEach").forGetter(o -> o.priceEach),
			ItemStack.CODEC.listOf().optionalFieldOf("stash", List.of()).forGetter(o -> o.stash),
			Codec.LONG.fieldOf("time").forGetter(o -> o.time)
	).apply(i, Order::new));

	public static final Codec<MarketState> CODEC = RecordCodecBuilder.create(i -> i.group(
			AUCTION_CODEC.listOf().optionalFieldOf("auctions", List.of()).forGetter(s -> s.auctions),
			ORDER_CODEC.listOf().optionalFieldOf("orders", List.of()).forGetter(s -> s.orders)
	).apply(i, MarketState::fromLists));

	// dataFixType = null: custom data, no vanilla data fixers.
	public static final PersistentStateType<MarketState> TYPE =
			new PersistentStateType<>("donutshop_market", () -> new MarketState(), CODEC, null);

	public final List<Auction> auctions = new ArrayList<>();
	public final List<Order> orders = new ArrayList<>();

	public MarketState() {
		this(true);
	}

	private MarketState(boolean seedShowcase) {
		if (!seedShowcase) return;
		// Starter marketplace stock keeps /ah and /orders populated in a fresh test world.
		// These are NPC showcase entries; real player listings/orders are stored alongside them.
		String[] sellers = {"PixelMiner", "CraftNova", "EnderWolf", "BlockSmith", "VoidRunner",
				"QuartzKing", "MossySteve", "NightCrafter", "RedstoneFox"};
		ItemStack[] stock = {
				new ItemStack(Items.ENDER_PEARL, 16), new ItemStack(Items.OBSIDIAN, 64),
				new ItemStack(Items.TOTEM_OF_UNDYING, 3), new ItemStack(Items.DIAMOND, 32),
				new ItemStack(Items.NETHERITE_INGOT, 4), new ItemStack(Items.GOLDEN_APPLE, 12),
				new ItemStack(Items.SHULKER_BOX, 1), new ItemStack(Items.BLAZE_ROD, 32),
				new ItemStack(Items.EMERALD, 64), new ItemStack(Items.EXPERIENCE_BOTTLE, 32),
				new ItemStack(Items.END_CRYSTAL, 16), new ItemStack(Items.ANCIENT_DEBRIS, 8),
				new ItemStack(Items.DIAMOND_BLOCK, 8), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2),
				new ItemStack(Items.ELYTRA, 1), new ItemStack(Items.TRIDENT, 1),
				new ItemStack(Items.NETHERITE_SCRAP, 16), new ItemStack(Items.SLIME_BLOCK, 32),
				new ItemStack(Items.GUNPOWDER, 64), new ItemStack(Items.STRING, 64),
				new ItemStack(Items.CREEPER_HEAD, 1), new ItemStack(Items.WITHER_SKELETON_SKULL, 1),
				new ItemStack(Items.DIAMOND_SWORD, 1), new ItemStack(Items.NETHERITE_PICKAXE, 1),
				new ItemStack(Items.IRON_BLOCK, 32), new ItemStack(Items.COPPER_BLOCK, 64),
				new ItemStack(Items.REDSTONE, 64), new ItemStack(Items.LAPIS_LAZULI, 64),
				new ItemStack(Items.ENDER_CHEST, 4), new ItemStack(Items.HOPPER, 16),
				new ItemStack(Items.BEACON, 1), new ItemStack(Items.SADDLE, 4),
				new ItemStack(Items.BOOKSHELF, 32), new ItemStack(Items.QUARTZ, 64),
				new ItemStack(Items.PHANTOM_MEMBRANE, 16), new ItemStack(Items.FIREWORK_ROCKET, 64),
				new ItemStack(Items.MAGMA_CREAM, 32), new ItemStack(Items.PRISMARINE_SHARD, 64),
				new ItemStack(Items.GHAST_TEAR, 8), new ItemStack(Items.HEART_OF_THE_SEA, 1),
				new ItemStack(Items.NETHERITE_BLOCK, 1), new ItemStack(Items.DIAMOND_HELMET, 1),
				new ItemStack(Items.DIAMOND_CHESTPLATE, 1), new ItemStack(Items.DIAMOND_LEGGINGS, 1),
				new ItemStack(Items.DIAMOND_BOOTS, 1)
		};
		for (int i = 0; i < stock.length; i++) {
			String npc = sellers[i % sellers.length];
			long price = (long) (250 + ((i * 7919L) % 4_500_000L)) * 100L;
			auctions.add(new Auction("npc-ah-" + i, java.util.UUID.nameUUIDFromBytes(npc.getBytes()).toString(),
					npc, stock[i], price, System.currentTimeMillis() - i * 60_000L));
		}

		Item[] wanted = {Items.ELYTRA, Items.NETHERITE_INGOT, Items.DIAMOND, Items.TOTEM_OF_UNDYING,
				Items.END_CRYSTAL, Items.OBSIDIAN, Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE,
				Items.SHULKER_BOX, Items.ANCIENT_DEBRIS, Items.GOLDEN_APPLE, Items.BEACON,
				Items.DIAMOND_BLOCK, Items.WITHER_SKELETON_SKULL, Items.CREEPER_HEAD,
				Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS,
				Items.NETHERITE_BOOTS, Items.TRIDENT, Items.ENDER_PEARL, Items.EXPERIENCE_BOTTLE,
				Items.FIREWORK_ROCKET, Items.GUNPOWDER, Items.SLIME_BLOCK, Items.EMERALD,
				Items.ENDER_CHEST, Items.HOPPER, Items.HEART_OF_THE_SEA, Items.NETHERITE_BLOCK,
				Items.DIAMOND_SWORD, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
				Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.GHAST_TEAR,
				Items.PHANTOM_MEMBRANE, Items.REDSTONE, Items.QUARTZ, Items.ENCHANTED_GOLDEN_APPLE,
				Items.BLAZE_ROD, Items.MAGMA_CREAM, Items.PRISMARINE_SHARD, Items.SADDLE,
				Items.TOTEM_OF_UNDYING
		};
		for (int i = 0; i < wanted.length; i++) {
			String npc = sellers[(i + 3) % sellers.length];
			int amount = 1 + (i % 24);
			long each = (long) (500 + ((i * 3571L) % 2_000_000L)) * 100L;
			orders.add(new Order("npc-order-" + i, java.util.UUID.nameUUIDFromBytes((npc + "-order").getBytes()).toString(),
					npc, net.minecraft.registry.Registries.ITEM.getId(wanted[i]).toString(), Map.of(), amount, 0, each, List.of(),
					System.currentTimeMillis() - i * 90_000L));
		}
	}

	private static MarketState fromLists(List<Auction> auctions, List<Order> orders) {
		MarketState state = new MarketState(false);
		state.auctions.addAll(auctions);
		state.orders.addAll(orders);
		return state;
	}
}

package com.donutshop.command;

import com.donutshop.config.ItemCatalog;
import com.donutshop.config.ShopConfig;
import com.donutshop.economy.Economy;
import com.donutshop.economy.Money;
import com.donutshop.gui.AuctionGui;
import com.donutshop.gui.EnchantAdminGui;
import com.donutshop.gui.OrderCreateGui;
import com.donutshop.gui.OrdersGui;
import com.donutshop.market.Market;
import com.donutshop.gui.SellGui;
import com.donutshop.gui.ShopMainGui;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.Optional;

public final class ShopCommands {
	private ShopCommands() {}

	private static final SuggestionProvider<ServerCommandSource> ITEM_SUGGESTIONS =
			(ctx, builder) -> CommandSource.suggestIdentifiers(Registries.ITEM.getIds(), builder);

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal("shop").executes(ctx -> {
			ShopMainGui.open(ctx.getSource().getPlayerOrThrow());
			return 1;
		}));

		dispatcher.register(CommandManager.literal("sell").executes(ctx -> {
			SellGui.open(ctx.getSource().getPlayerOrThrow());
			return 1;
		}));

		dispatcher.register(balanceCommand("bal"));
		dispatcher.register(balanceCommand("balance"));

		dispatcher.register(ahCommand());
		dispatcher.register(orderCommand("order"));
		dispatcher.register(orderCommand("orders"));

		dispatcher.register(adminCommand());
	}

	// ------------------------------------------------------------------ /ah

	private static double parsePrice(String raw) throws CommandSyntaxException {
		double v = Money.parse(raw);
		if (v <= 0) {
			throw new SimpleCommandExceptionType(Text.literal("Invalid price. Examples: 5000, 850k, 1.5m, 2b")).create();
		}
		return v;
	}

	private static LiteralArgumentBuilder<ServerCommandSource> ahCommand() {
		return CommandManager.literal("ah")
				.executes(ctx -> {
					AuctionGui.open(ctx.getSource().getPlayerOrThrow(), null, false, 0, 0);
					return 1;
				})
				.then(CommandManager.literal("sell")
						.then(CommandManager.argument("price", StringArgumentType.word())
								.executes(ctx -> {
									ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
									long cents = Money.toCents(parsePrice(StringArgumentType.getString(ctx, "price")));
									String err = Market.list(player, cents);
									if (err != null) {
										throw new SimpleCommandExceptionType(Text.literal(err)).create();
									}
									ctx.getSource().sendFeedback(() -> Text.literal("Listed your item for " + Money.format(cents)
											+ ". Manage it with /ah > Your Listings.").formatted(Formatting.GREEN), false);
									return 1;
								})))
				.then(CommandManager.argument("search", StringArgumentType.greedyString())
						.executes(ctx -> {
							AuctionGui.open(ctx.getSource().getPlayerOrThrow(),
									StringArgumentType.getString(ctx, "search"), false, 0, 0);
							return 1;
						}));
	}

	// ------------------------------------------------------------------ /order, /orders

	private static LiteralArgumentBuilder<ServerCommandSource> orderCommand(String name) {
		return CommandManager.literal(name)
				.executes(ctx -> {
					OrdersGui.open(ctx.getSource().getPlayerOrThrow(), null, false, 0);
					return 1;
				})
				.then(CommandManager.literal("new")
						.then(itemArg()
								.then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 100000))
										.then(CommandManager.argument("price", StringArgumentType.word())
												.executes(ctx -> {
													ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
													Item item = resolve(ctx);
													if (ItemCatalog.isHardBlacklisted(Registries.ITEM.getId(item))) {
														throw NOT_ALLOWED.create();
													}
													int amount = IntegerArgumentType.getInteger(ctx, "amount");
													long cents = Money.toCents(parsePrice(StringArgumentType.getString(ctx, "price")));
													OrderCreateGui.open(player, item, amount, cents);
													return 1;
												})))))
				.then(CommandManager.argument("search", StringArgumentType.greedyString())
						.executes(ctx -> {
							OrdersGui.open(ctx.getSource().getPlayerOrThrow(),
									StringArgumentType.getString(ctx, "search"), false, 0);
							return 1;
						}));
	}

	// ------------------------------------------------------------------ /bal

	private static LiteralArgumentBuilder<ServerCommandSource> balanceCommand(String name) {
		return CommandManager.literal(name)
				.executes(ctx -> {
					ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
					long bal = Economy.balance(ctx.getSource().getServer(), player.getUuid());
					ctx.getSource().sendFeedback(() -> Text.literal("Balance: ").formatted(Formatting.GOLD)
							.append(Text.literal(Money.exact(bal)).formatted(Formatting.GREEN)), false);
					return 1;
				})
				.then(CommandManager.argument("player", EntityArgumentType.player())
						.executes(ctx -> {
							ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
							long bal = Economy.balance(ctx.getSource().getServer(), target.getUuid());
							ctx.getSource().sendFeedback(() -> Text.literal(target.getName().getString() + "'s balance: ")
									.formatted(Formatting.GOLD)
									.append(Text.literal(Money.exact(bal)).formatted(Formatting.GREEN)), false);
							return 1;
						}));
	}

	// ------------------------------------------------------------------ /shopadmin

	private static LiteralArgumentBuilder<ServerCommandSource> adminCommand() {
		return CommandManager.literal("shopadmin")
				.requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
				.executes(ShopCommands::help)

				.then(CommandManager.literal("reload").executes(ctx -> {
					ShopConfig.load();
					feedback(ctx, "Config reloaded (" + ShopConfig.get().items.size() + " items).");
					return 1;
				}))

				.then(CommandManager.literal("setbuy")
						.then(itemArg().then(CommandManager.argument("price", DoubleArgumentType.doubleArg(0))
								.executes(ctx -> setBuy(ctx, DoubleArgumentType.getDouble(ctx, "price"))))))

				.then(CommandManager.literal("setsell")
						.then(itemArg().then(CommandManager.argument("price", DoubleArgumentType.doubleArg(0))
								.executes(ctx -> setSell(ctx, DoubleArgumentType.getDouble(ctx, "price"))))))

				.then(CommandManager.literal("remove")
						.then(itemArg().executes(ShopCommands::remove)))

				.then(CommandManager.literal("blacklist")
						.then(CommandManager.literal("buy").then(itemArg().executes(ctx -> blacklist(ctx, true, false))))
						.then(CommandManager.literal("sell").then(itemArg().executes(ctx -> blacklist(ctx, false, true))))
						.then(CommandManager.literal("both").then(itemArg().executes(ctx -> blacklist(ctx, true, true)))))

				.then(CommandManager.literal("trim")
						.then(CommandManager.argument("enabled", BoolArgumentType.bool())
								.then(CommandManager.argument("chance", DoubleArgumentType.doubleArg(0, 100))
										.executes(ShopCommands::trim))))

				.then(CommandManager.literal("durability")
						.then(CommandManager.argument("enabled", BoolArgumentType.bool())
								.then(CommandManager.argument("min", IntegerArgumentType.integer(1, 100))
										.then(CommandManager.argument("max", IntegerArgumentType.integer(1, 100))
												.executes(ShopCommands::durability)))))

				.then(CommandManager.literal("enchants")
						.then(itemArg().executes(ShopCommands::enchants)))

				.then(CommandManager.literal("givemoney")
						.then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0.01))
								.executes(ctx -> giveMoney(ctx, ctx.getSource().getPlayerOrThrow()))
								.then(CommandManager.argument("player", EntityArgumentType.player())
										.executes(ctx -> giveMoney(ctx, EntityArgumentType.getPlayer(ctx, "player"))))));
	}

	private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Identifier> itemArg() {
		return CommandManager.argument("item", IdentifierArgumentType.identifier()).suggests(ITEM_SUGGESTIONS);
	}

	private static int help(CommandContext<ServerCommandSource> ctx) {
		String[] lines = {
				"/shopadmin reload",
				"/shopadmin setbuy <item> <price>",
				"/shopadmin setsell <item> <price>",
				"/shopadmin remove <item>",
				"/shopadmin blacklist <buy|sell|both> <item>",
				"/shopadmin trim <enabled> <chance 0-100>",
				"/shopadmin durability <enabled> <min%> <max%>",
				"/shopadmin enchants <item>",
				"/shopadmin givemoney <amount> [player]"
		};
		for (String line : lines) {
			ctx.getSource().sendFeedback(() -> Text.literal(line).formatted(Formatting.YELLOW), false);
		}
		return 1;
	}

	// ------------------------------------------------------------------ handlers

	private static final SimpleCommandExceptionType NOT_ALLOWED =
			new SimpleCommandExceptionType(Text.literal("That item can never be bought or sold (operator/unobtainable item)."));

	private static Item resolve(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
		Identifier id = IdentifierArgumentType.getIdentifier(ctx, "item");
		Optional<Item> item = Registries.ITEM.getOptionalValue(id);
		if (item.isEmpty() || item.get() == Items.AIR) {
			throw new SimpleCommandExceptionType(Text.literal("Unknown item: " + id)).create();
		}
		return item.get();
	}

	private static String keyOf(Item item) {
		return Registries.ITEM.getId(item).toString();
	}

	private static void feedback(CommandContext<ServerCommandSource> ctx, String message) {
		ctx.getSource().sendFeedback(() -> Text.literal("[Shop] ").formatted(Formatting.GOLD)
				.append(Text.literal(message).formatted(Formatting.WHITE)), true);
	}

	private static int setBuy(CommandContext<ServerCommandSource> ctx, double price) throws CommandSyntaxException {
		Item item = resolve(ctx);
		Identifier id = Registries.ITEM.getId(item);
		if (ItemCatalog.isHardBlacklisted(id)) throw NOT_ALLOWED.create();
		ShopConfig cfg = ShopConfig.get();
		ShopConfig.ItemEntry e = cfg.ensureEntry(item, id);
		e.buy = price;
		cfg.buyBlacklist.remove(id.toString());
		cfg.save();
		feedback(ctx, "Buy price of " + id + " set to " + Money.format(Money.toCents(price)) + ".");
		return 1;
	}

	private static int setSell(CommandContext<ServerCommandSource> ctx, double price) throws CommandSyntaxException {
		Item item = resolve(ctx);
		Identifier id = Registries.ITEM.getId(item);
		if (ItemCatalog.isHardBlacklisted(id)) throw NOT_ALLOWED.create();
		ShopConfig cfg = ShopConfig.get();
		ShopConfig.ItemEntry e = cfg.ensureEntry(item, id);
		e.sell = price;
		cfg.sellBlacklist.remove(id.toString());
		cfg.save();
		feedback(ctx, "Sell price of " + id + " set to " + Money.format(Money.toCents(price)) + ".");
		return 1;
	}

	private static int remove(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
		Item item = resolve(ctx);
		String key = keyOf(item);
		ShopConfig cfg = ShopConfig.get();
		cfg.items.remove(key);
		cfg.removedItems.add(key);
		cfg.save();
		feedback(ctx, key + " removed from the shop (use setbuy/setsell to add it back).");
		return 1;
	}

	private static int blacklist(CommandContext<ServerCommandSource> ctx, boolean buy, boolean sell) throws CommandSyntaxException {
		Item item = resolve(ctx);
		String key = keyOf(item);
		ShopConfig cfg = ShopConfig.get();
		if (buy) cfg.buyBlacklist.add(key);
		if (sell) cfg.sellBlacklist.add(key);
		cfg.save();
		feedback(ctx, key + " blacklisted for " + (buy && sell ? "buying and selling" : buy ? "buying" : "selling") + ".");
		return 1;
	}

	private static int trim(CommandContext<ServerCommandSource> ctx) {
		boolean enabled = BoolArgumentType.getBool(ctx, "enabled");
		double chance = DoubleArgumentType.getDouble(ctx, "chance");
		ShopConfig cfg = ShopConfig.get();
		cfg.randomTrims.enabled = enabled;
		cfg.randomTrims.chance = chance;
		cfg.save();
		feedback(ctx, "Random armor trims " + (enabled ? "enabled" : "disabled") + " at " + chance + "% chance.");
		return 1;
	}

	private static int durability(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
		boolean enabled = BoolArgumentType.getBool(ctx, "enabled");
		int min = IntegerArgumentType.getInteger(ctx, "min");
		int max = IntegerArgumentType.getInteger(ctx, "max");
		if (min > max) {
			throw new SimpleCommandExceptionType(Text.literal("min must be less than or equal to max.")).create();
		}
		ShopConfig cfg = ShopConfig.get();
		cfg.randomDurability.enabled = enabled;
		cfg.randomDurability.minPercent = min;
		cfg.randomDurability.maxPercent = max;
		cfg.save();
		feedback(ctx, "Random durability " + (enabled ? "enabled" : "disabled") + " (" + min + "% - " + max + "%).");
		return 1;
	}

	private static int enchants(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
		ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
		Item item = resolve(ctx);
		String key = keyOf(item);
		ShopConfig.ItemEntry entry = ShopConfig.get().entry(key);
		if (entry == null) {
			throw new SimpleCommandExceptionType(Text.literal(key + " is not in the shop. Use /shopadmin setbuy first.")).create();
		}
		EnchantAdminGui.open(player, item, key, entry);
		return 1;
	}

	private static int giveMoney(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity target) {
		double amount = DoubleArgumentType.getDouble(ctx, "amount");
		long cents = Money.toCents(amount);
		Economy.add(ctx.getSource().getServer(), target.getUuid(), cents);
		feedback(ctx, "Gave " + Money.exact(cents) + " to " + target.getName().getString() + ".");
		return 1;
	}
}

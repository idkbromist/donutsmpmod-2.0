package com.donutshop.economy;

import com.donutshop.config.ShopConfig;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/** Small facade over the persistent economy state. All amounts are in cents. */
public final class Economy {
	private Economy() {}

	private static EconomyState state(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(EconomyState.TYPE);
	}

	public static long balance(MinecraftServer server, UUID player) {
		return state(server).get(player, ShopConfig.get().startingCents());
	}

	public static void add(MinecraftServer server, UUID player, long cents) {
		EconomyState s = state(server);
		long current = s.get(player, ShopConfig.get().startingCents());
		s.set(player, current + cents);
	}

	/** Withdraws money if the player can afford it. */
	public static boolean take(MinecraftServer server, UUID player, long cents) {
		EconomyState s = state(server);
		long current = s.get(player, ShopConfig.get().startingCents());
		if (current < cents) return false;
		s.set(player, current - cents);
		return true;
	}
}

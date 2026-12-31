package com.donutshop;

import com.donutshop.command.ShopCommands;
import com.donutshop.config.ShopConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DonutShopMod implements ModInitializer {
	public static final String MOD_ID = "donutshop";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static MinecraftServer server;

	/** The running (dedicated or integrated) server, or null when none is running. */
	public static MinecraftServer server() {
		return server;
	}

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register(
				(dispatcher, registryAccess, environment) -> ShopCommands.register(dispatcher));

		ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			server = s;
			// Loaded after data packs/tags exist so items can be classified correctly.
			ShopConfig.load();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
		LOGGER.info("Donut Shop loaded.");
	}
}

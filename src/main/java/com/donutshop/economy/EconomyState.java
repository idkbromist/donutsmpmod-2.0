package com.donutshop.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-world player balances, saved automatically with the world
 * (data/donutshop_economy.dat inside the world folder).
 */
public class EconomyState extends PersistentState {
	public static final Codec<EconomyState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(Codec.STRING, Codec.LONG)
					.optionalFieldOf("balances", Map.of())
					.forGetter(state -> state.balances)
	).apply(instance, EconomyState::fromMap));

	// dataFixType = null: this custom data has no vanilla data fixers.
	public static final PersistentStateType<EconomyState> TYPE =
			new PersistentStateType<>("donutshop_economy", () -> new EconomyState(), CODEC, null);

	private final Map<String, Long> balances = new HashMap<>();

	public EconomyState() {}

	private static EconomyState fromMap(Map<String, Long> map) {
		EconomyState state = new EconomyState();
		state.balances.putAll(map);
		return state;
	}

	/** Returns the balance in cents, creating the account with the starting balance if needed. */
	public long get(UUID id, long startingCents) {
		String key = id.toString();
		Long value = balances.get(key);
		if (value == null) {
			balances.put(key, startingCents);
			markDirty();
			return startingCents;
		}
		return value;
	}

	public void set(UUID id, long cents) {
		balances.put(id.toString(), cents);
		markDirty();
	}
}

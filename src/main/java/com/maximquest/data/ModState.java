package com.maximquest.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.maximquest.MaximQuest;
import com.maximquest.market.BuyOrder;
import com.maximquest.market.Listing;

/** Everything the mod saves with the world. */
public class ModState extends SavedData {
	public final Map<UUID, PlayerQuests> players = new HashMap<>();
	public final List<Listing> listings = new ArrayList<>();
	public final List<BuyOrder> buyOrders = new ArrayList<>();
	/** Escrow waiting to be collected: earnings and anything that didn't fit in an inventory. */
	public final Map<UUID, List<ItemStack>> bins = new HashMap<>();
	private final Map<String, Set<Long>> placed = new HashMap<>();

	public ModState() {
	}

	private ModState(Map<UUID, PlayerQuests> players, List<Listing> listings, Map<UUID, List<ItemStack>> bins,
			Map<String, List<Long>> placed, List<BuyOrder> buyOrders) {
		this.buyOrders.addAll(buyOrders);
		this.players.putAll(players);
		this.listings.addAll(listings);
		bins.forEach((id, stacks) -> this.bins.put(id, new ArrayList<>(stacks)));
		placed.forEach((dimension, positions) -> this.placed.put(dimension, new HashSet<>(positions)));
	}

	private Map<String, List<Long>> placedAsLists() {
		Map<String, List<Long>> result = new HashMap<>();
		placed.forEach((dimension, positions) -> result.put(dimension, new ArrayList<>(positions)));
		return result;
	}

	private static final Codec<ModState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, PlayerQuests.CODEC).fieldOf("players").forGetter((ModState s) -> s.players),
			Listing.CODEC.listOf().fieldOf("listings").forGetter((ModState s) -> s.listings),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.CODEC.listOf()).fieldOf("bins").forGetter((ModState s) -> s.bins),
			Codec.unboundedMap(Codec.STRING, Codec.LONG.listOf()).fieldOf("placed").forGetter((ModState s) -> s.placedAsLists()),
			// Optional, so worlds saved before buy orders existed still load.
			BuyOrder.CODEC.listOf().optionalFieldOf("buy_orders", List.of()).forGetter((ModState s) -> s.buyOrders)
	).apply(instance, ModState::new));

	private static final SavedDataType<ModState> TYPE = new SavedDataType<>(
			MaximQuest.id("state"), ModState::new, CODEC, null);

	public static ModState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public Set<Long> placedIn(String dimension) {
		return placed.computeIfAbsent(dimension, key -> new HashSet<>());
	}

	public List<ItemStack> bin(UUID player) {
		return bins.computeIfAbsent(player, key -> new ArrayList<>());
	}

	/** Adds to escrow, merging with stacks of the same item. */
	public void addToBin(UUID player, ItemStack input) {
		ItemStack stack = input.copy();
		List<ItemStack> bin = bin(player);
		for (ItemStack existing : bin) {
			if (stack.isEmpty()) break;
			if (!ItemStack.isSameItemSameComponents(existing, stack)) continue;
			int moved = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
			if (moved > 0) {
				existing.grow(moved);
				stack.shrink(moved);
			}
		}
		if (!stack.isEmpty()) bin.add(stack);
		setDirty();
	}
}

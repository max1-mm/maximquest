package com.maximquest.quest;

import java.util.List;

/** A milestone every 15 claimed quests. Tiers are numbered from 1 and never run out. */
public final class Milestones {
	private Milestones() {
	}

	public static final int STEP = 15;

	public record Item(String id, int count) {
	}

	public record Reward(List<Item> items, int xp) {
	}

	private static Item item(String path, int count) {
		return new Item("minecraft:" + path, count);
	}

	private static final List<Reward> TIERS = List.of(
			new Reward(List.of(item("iron_ingot", 16)), 250),
			new Reward(List.of(item("gold_ingot", 16), item("golden_apple", 2)), 500),
			new Reward(List.of(item("diamond", 8)), 800),
			new Reward(List.of(item("diamond", 12), item("emerald", 24)), 1100),
			new Reward(List.of(item("diamond", 20), item("golden_apple", 6)), 1500),
			new Reward(List.of(item("diamond", 24), item("netherite_scrap", 4)), 2000),
			new Reward(List.of(item("netherite_ingot", 2), item("diamond", 24)), 2500),
			new Reward(List.of(item("netherite_ingot", 3), item("enchanted_golden_apple", 1)), 3000),
			new Reward(List.of(item("netherite_ingot", 4), item("totem_of_undying", 1)), 3500),
			new Reward(List.of(item("netherite_ingot", 6), item("nether_star", 1)), 5000));

	public static Reward reward(int tier) {
		if (tier <= TIERS.size()) return TIERS.get(tier - 1);
		// Beyond the table, every tier adds one more ingot and some XP.
		int extra = tier - TIERS.size();
		return new Reward(List.of(item("netherite_ingot", 6 + extra), item("nether_star", 1)), 5000 + 500 * extra);
	}
}

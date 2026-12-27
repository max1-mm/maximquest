package com.maximquest.quest;

import static com.maximquest.quest.QuestType.COLLECT;
import static com.maximquest.quest.QuestType.CRAFT;
import static com.maximquest.quest.QuestType.FORAGE;
import static com.maximquest.quest.QuestType.KILL;
import static com.maximquest.quest.QuestType.MINE;
import static com.maximquest.quest.Rarity.COMMON;
import static com.maximquest.quest.Rarity.EPIC;
import static com.maximquest.quest.Rarity.LEGENDARY;
import static com.maximquest.quest.Rarity.MYTHIC;
import static com.maximquest.quest.Rarity.RARE;
import static com.maximquest.quest.Rarity.UNCOMMON;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Every possible quest and reward. Edit this file to rebalance the mod. */
public final class QuestPool {
	private QuestPool() {
	}

	/** netheriteMin/Max of 0 means "use the normal rarity loot table". */
	public record Entry(QuestType type, Rarity rarity, String target, int min, int max, int netheriteMin, int netheriteMax) {
	}

	private record Loot(String item, double weight, int min, int max) {
	}

	private static final int XP_PER_NETHERITE = 500;

	private static final double RAW_CHANCE = 0.4;
	private static final double RAW_BONUS = 1.25;
	/** Completed quests after which rarity odds stop improving. */
	public static final int RARITY_CAP = 150;

	private static final List<Entry> ENTRIES = new ArrayList<>();
	/** Block ids used by mine/gather quests; player-placed copies of these don't count. */
	private static final Set<String> TRACKED_BLOCKS = new HashSet<>();

	private static void add(QuestType type, Rarity rarity, String target, int min, int max) {
		add(type, rarity, target, min, max, 0, 0);
	}

	private static void add(QuestType type, Rarity rarity, String target, int min, int max, int netMin, int netMax) {
		ENTRIES.add(new Entry(type, rarity, "minecraft:" + target, min, max, netMin, netMax));
		if (type == MINE || type == FORAGE) TRACKED_BLOCKS.add("minecraft:" + target);
	}

	/** Custom mining quests can target blocks outside the pool. */
	static void track(String id) {
		TRACKED_BLOCKS.add(id);
	}

	public static boolean isTrackedBlock(String id) {
		return TRACKED_BLOCKS.contains(id);
	}

	static {
		add(CRAFT, COMMON, "torch", 32, 64);
		add(CRAFT, COMMON, "bread", 6, 16);
		add(CRAFT, COMMON, "chest", 4, 10);
		add(CRAFT, COMMON, "ladder", 12, 32);
		add(CRAFT, COMMON, "stone_pickaxe", 1, 3);
		add(CRAFT, UNCOMMON, "bucket", 2, 5);
		add(CRAFT, UNCOMMON, "shield", 1, 3);
		add(CRAFT, UNCOMMON, "rail", 16, 48);
		add(CRAFT, UNCOMMON, "iron_pickaxe", 1, 2);
		add(CRAFT, RARE, "piston", 4, 10);
		add(CRAFT, RARE, "golden_apple", 2, 4);
		add(CRAFT, RARE, "bookshelf", 4, 12);
		add(CRAFT, RARE, "diamond_pickaxe", 1, 1);
		add(CRAFT, EPIC, "ender_chest", 1, 2);
		add(CRAFT, EPIC, "jukebox", 1, 2);
		add(CRAFT, EPIC, "brewing_stand", 2, 4);
		add(CRAFT, LEGENDARY, "conduit", 1, 1);
		add(CRAFT, MYTHIC, "beacon", 1, 1);
		add(CRAFT, MYTHIC, "mace", 1, 1);

		add(MINE, COMMON, "stone", 32, 96);
		add(MINE, COMMON, "andesite", 16, 48);
		add(MINE, COMMON, "coal_ore", 8, 24);
		add(MINE, COMMON, "copper_ore", 8, 24);
		add(MINE, COMMON, "iron_ore", 6, 16);
		add(MINE, UNCOMMON, "deepslate_coal_ore", 6, 16);
		add(MINE, UNCOMMON, "deepslate_iron_ore", 6, 16);
		add(MINE, UNCOMMON, "gold_ore", 4, 10);
		add(MINE, UNCOMMON, "nether_quartz_ore", 12, 32);
		add(MINE, UNCOMMON, "deepslate_redstone_ore", 8, 20);
		add(MINE, RARE, "deepslate_gold_ore", 4, 12);
		add(MINE, RARE, "deepslate_lapis_ore", 4, 8);
		add(MINE, RARE, "deepslate_diamond_ore", 2, 6);
		add(MINE, RARE, "obsidian", 8, 20);
		add(MINE, EPIC, "emerald_ore", 1, 3);
		add(MINE, LEGENDARY, "deepslate_emerald_ore", 1, 2);
		add(MINE, LEGENDARY, "ancient_debris", 2, 5);
		add(MINE, MYTHIC, "ancient_debris", 8, 12);

		add(FORAGE, COMMON, "oak_log", 16, 48);
		add(FORAGE, COMMON, "birch_log", 16, 48);
		add(FORAGE, COMMON, "spruce_log", 16, 48);
		add(FORAGE, COMMON, "dandelion", 8, 16);
		add(FORAGE, COMMON, "poppy", 8, 16);
		add(FORAGE, COMMON, "sugar_cane", 16, 32);
		add(FORAGE, UNCOMMON, "jungle_log", 16, 48);
		add(FORAGE, UNCOMMON, "dark_oak_log", 16, 48);
		add(FORAGE, UNCOMMON, "cactus", 8, 24);
		add(FORAGE, UNCOMMON, "pumpkin", 6, 16);
		add(FORAGE, UNCOMMON, "blue_orchid", 4, 10);
		add(FORAGE, RARE, "cherry_log", 16, 32);
		add(FORAGE, RARE, "mangrove_log", 16, 32);
		add(FORAGE, RARE, "crimson_stem", 16, 32);
		add(FORAGE, RARE, "warped_stem", 16, 32);
		add(FORAGE, EPIC, "pale_oak_log", 16, 32);
		add(FORAGE, EPIC, "spore_blossom", 1, 3);
		add(FORAGE, LEGENDARY, "chorus_flower", 8, 16);

		add(COLLECT, COMMON, "rotten_flesh", 16, 32);
		add(COLLECT, COMMON, "bone", 8, 24);
		add(COLLECT, COMMON, "string", 8, 24);
		add(COLLECT, COMMON, "leather", 6, 12);
		add(COLLECT, COMMON, "apple", 4, 10);
		add(COLLECT, UNCOMMON, "ender_pearl", 4, 12);
		add(COLLECT, UNCOMMON, "gunpowder", 8, 16);
		add(COLLECT, UNCOMMON, "slime_ball", 8, 16);
		add(COLLECT, RARE, "blaze_rod", 6, 12);
		add(COLLECT, RARE, "glow_ink_sac", 4, 8);
		add(COLLECT, RARE, "name_tag", 1, 1);
		add(COLLECT, EPIC, "ghast_tear", 2, 5);
		add(COLLECT, EPIC, "nautilus_shell", 2, 5);
		add(COLLECT, EPIC, "phantom_membrane", 4, 10);
		add(COLLECT, LEGENDARY, "echo_shard", 3, 8);
		add(COLLECT, LEGENDARY, "heart_of_the_sea", 1, 1);
		add(COLLECT, LEGENDARY, "totem_of_undying", 1, 1);
		add(COLLECT, MYTHIC, "nether_star", 1, 1);
		add(COLLECT, MYTHIC, "enchanted_golden_apple", 1, 1);
		add(COLLECT, MYTHIC, "heavy_core", 1, 1);

		add(KILL, COMMON, "zombie", 8, 20);
		add(KILL, COMMON, "skeleton", 8, 16);
		add(KILL, COMMON, "spider", 6, 14);
		add(KILL, COMMON, "cow", 5, 10);
		add(KILL, UNCOMMON, "creeper", 5, 12);
		add(KILL, UNCOMMON, "enderman", 3, 10);
		add(KILL, UNCOMMON, "slime", 6, 12);
		add(KILL, RARE, "blaze", 6, 12);
		add(KILL, RARE, "ghast", 2, 5);
		add(KILL, RARE, "pillager", 5, 10);
		add(KILL, RARE, "guardian", 6, 12);
		add(KILL, EPIC, "wither_skeleton", 6, 15);
		add(KILL, EPIC, "evoker", 1, 2);
		add(KILL, EPIC, "ravager", 1, 2);
		add(KILL, EPIC, "breeze", 3, 6);
		add(KILL, LEGENDARY, "elder_guardian", 1, 1);
		add(KILL, LEGENDARY, "ender_dragon", 1, 1, 2, 6);
		add(KILL, MYTHIC, "wither", 1, 1, 3, 8);
		add(KILL, MYTHIC, "warden", 1, 1, 5, 12);
	}

	private static List<Loot> table(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> List.of(
					new Loot("coal", 46, 6, 16), new Loot("iron_ingot", 39, 2, 6), new Loot("gold_ingot", 14, 1, 4),
					new Loot("diamond", 0.5, 1, 1), new Loot("emerald", 0.5, 1, 1));
			case UNCOMMON -> List.of(
					new Loot("iron_ingot", 46, 4, 10), new Loot("gold_ingot", 32, 3, 8),
					new Loot("diamond", 15, 1, 2), new Loot("emerald", 7, 1, 3));
			case RARE -> List.of(
					new Loot("iron_ingot", 28, 8, 20), new Loot("gold_ingot", 30, 6, 14),
					new Loot("diamond", 26, 2, 4), new Loot("emerald", 16, 3, 8));
			case EPIC -> List.of(
					new Loot("gold_ingot", 25, 12, 24), new Loot("diamond", 42, 3, 7),
					new Loot("emerald", 29, 6, 14), new Loot("netherite_scrap", 4, 1, 1));
			case LEGENDARY -> List.of(
					new Loot("diamond", 40, 6, 14), new Loot("emerald", 32, 12, 24),
					new Loot("netherite_scrap", 22, 1, 3), new Loot("netherite_ingot", 6, 1, 1));
			case MYTHIC -> List.of(
					new Loot("diamond", 30, 16, 32), new Loot("emerald", 25, 24, 48),
					new Loot("netherite_ingot", 45, 1, 4));
		};
	}

	private static int between(Random random, int min, int max) {
		return min + random.nextInt(max - min + 1);
	}

	/** Spawn weight after a player has completed this many quests. Changes stop at RARITY_CAP. */
	public static double weight(Rarity rarity, int completed) {
		double progress = Math.min(1.0, (double) completed / RARITY_CAP);
		double change = switch (rarity) {
			case COMMON -> -0.5;
			case UNCOMMON -> 0;
			case RARE -> 0.5;
			case EPIC -> 1.0;
			case LEGENDARY -> 1.5;
			case MYTHIC -> 2.0;
		};
		return rarity.weight * (1 + progress * change);
	}

	/** Chance from 0 to 100 of a new quest having this rarity. */
	public static double chance(Rarity rarity, int completed) {
		double total = 0;
		for (Rarity other : Rarity.values()) total += weight(other, completed);
		return 100 * weight(rarity, completed) / total;
	}

	private static Rarity rollRarity(Random random, int completed) {
		double roll = random.nextDouble() * 100;
		for (Rarity rarity : Rarity.values()) {
			roll -= chance(rarity, completed);
			if (roll < 0) return rarity;
		}
		return COMMON;
	}

	/** Creates a quest whose objective is not already in the taken set. */
	public static Quest generate(Random random, Set<String> taken, int completed) {
		Rarity rarity = rollRarity(random, completed);
		List<Entry> options = ENTRIES.stream()
				.filter(e -> e.rarity() == rarity && !taken.contains(e.type() + e.target()))
				.toList();
		if (options.isEmpty()) options = ENTRIES;

		// Pick the type first so the big categories don't crowd out the others.
		List<QuestType> types = options.stream().map(Entry::type).distinct().toList();
		QuestType type = types.get(random.nextInt(types.size()));
		List<Entry> ofType = options.stream().filter(e -> e.type() == type).toList();
		Entry entry = ofType.get(random.nextInt(ofType.size()));

		int amount = between(random, entry.min(), entry.max());
		boolean big = entry.max() > entry.min() && amount >= entry.min() + (entry.max() - entry.min()) * 2 / 3;
		int difficulty = Math.min(6, entry.rarity().ordinal() + 1 + (big ? 1 : 0));
		double bonus = big ? 1.25 : 1.0;

		// Both rewards are rolled; the player picks one when claiming.
		String rewardItem;
		int rewardCount;
		int xp;

		if (entry.netheriteMax() > 0) {
			rewardItem = "minecraft:netherite_ingot";
			rewardCount = between(random, entry.netheriteMin(), entry.netheriteMax());
			xp = rewardCount * XP_PER_NETHERITE;
		} else {
			xp = (int) (between(random, entry.rarity().minXp, entry.rarity().maxXp) * bonus);
			List<Loot> table = table(entry.rarity());
			double total = table.stream().mapToDouble(Loot::weight).sum();
			double roll = random.nextDouble() * total;
			Loot chosen = table.get(0);
			for (Loot loot : table) {
				roll -= loot.weight();
				if (roll < 0) {
					chosen = loot;
					break;
				}
			}
			rewardItem = "minecraft:" + chosen.item();
			rewardCount = (int) Math.ceil(between(random, chosen.min(), chosen.max()) * bonus);

			// Iron and gold sometimes come raw, with a quarter more of them (rounded up).
			boolean metal = chosen.item().equals("iron_ingot") || chosen.item().equals("gold_ingot");
			if (metal && random.nextDouble() < RAW_CHANCE) {
				rewardItem = "minecraft:raw_" + chosen.item().replace("_ingot", "");
				rewardCount = (int) Math.ceil(rewardCount * RAW_BONUS);
			}
		}

		return new Quest(UUID.randomUUID(), entry.type(), entry.target(), amount, entry.rarity(), difficulty,
				rewardItem, rewardCount, xp, 0, false, false, false);
	}
}

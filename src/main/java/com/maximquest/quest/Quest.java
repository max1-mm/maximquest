package com.maximquest.quest;

import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;

public final class Quest {
	public final UUID id;
	public final QuestType type;
	public final String target;
	public final int amount;
	public final Rarity rarity;
	public final int difficulty;
	public String rewardItem;
	public int rewardCount;
	public final int xp;
	public int progress;
	public boolean pinned;
	public boolean announced;
	/** Made with /quests custom; claiming it does not count towards milestones. */
	public final boolean custom;
	/** Set by /quests complete: claiming needs no items and takes none. */
	public boolean filled;

	public Quest(UUID id, QuestType type, String target, int amount, Rarity rarity, int difficulty,
			String rewardItem, int rewardCount, int xp, int progress, boolean pinned, boolean announced, boolean custom) {
		this.id = id;
		this.type = type;
		this.target = target;
		this.amount = amount;
		this.rarity = rarity;
		this.difficulty = difficulty;
		this.rewardItem = rewardItem;
		this.rewardCount = rewardCount;
		this.xp = xp;
		this.progress = progress;
		this.pinned = pinned;
		this.announced = announced;
		this.custom = custom;
	}

	private Quest(UUID id, QuestType type, String target, int amount, Rarity rarity, int difficulty,
			String rewardItem, int rewardCount, int xp, int progress, boolean pinned, boolean announced, boolean custom,
			boolean filled) {
		this(id, type, target, amount, rarity, difficulty, rewardItem, rewardCount, xp, progress, pinned, announced, custom);
		this.filled = filled;
	}

	public static final Codec<Quest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.STRING_CODEC.fieldOf("id").forGetter((Quest q) -> q.id),
			Codec.STRING.xmap(QuestType::valueOf, QuestType::name).fieldOf("type").forGetter((Quest q) -> q.type),
			Codec.STRING.fieldOf("target").forGetter((Quest q) -> q.target),
			Codec.INT.fieldOf("amount").forGetter((Quest q) -> q.amount),
			Codec.STRING.xmap(Rarity::valueOf, Rarity::name).fieldOf("rarity").forGetter((Quest q) -> q.rarity),
			Codec.INT.fieldOf("difficulty").forGetter((Quest q) -> q.difficulty),
			Codec.STRING.fieldOf("reward_item").forGetter((Quest q) -> q.rewardItem),
			Codec.INT.fieldOf("reward_count").forGetter((Quest q) -> q.rewardCount),
			Codec.INT.fieldOf("xp").forGetter((Quest q) -> q.xp),
			Codec.INT.fieldOf("progress").forGetter((Quest q) -> q.progress),
			Codec.BOOL.fieldOf("pinned").forGetter((Quest q) -> q.pinned),
			Codec.BOOL.fieldOf("announced").forGetter((Quest q) -> q.announced),
			Codec.BOOL.optionalFieldOf("custom", false).forGetter((Quest q) -> q.custom),
			Codec.BOOL.optionalFieldOf("filled", false).forGetter((Quest q) -> q.filled)
	).apply(instance, Quest::new));
}

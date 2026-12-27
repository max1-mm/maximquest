package com.maximquest.data;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import com.maximquest.quest.Quest;

public final class PlayerQuests {
	public final List<Quest> quests = new ArrayList<>();
	public int skipTokens;
	/** Ticks spent in the world towards the next Skip Token. */
	public int tokenTicks;
	/** Quests claimed, which drives milestones and rarity odds. */
	public int completed;
	public final List<Integer> claimedMilestones = new ArrayList<>();

	/** Turned off with /quests messages off. */
	public boolean messages = true;

	public PlayerQuests() {
	}

	private PlayerQuests(List<Quest> quests, int skipTokens, int tokenTicks, int completed, List<Integer> claimedMilestones,
			boolean messages) {
		this.quests.addAll(quests);
		this.skipTokens = skipTokens;
		this.tokenTicks = tokenTicks;
		this.completed = completed;
		this.claimedMilestones.addAll(claimedMilestones);
		this.messages = messages;
	}

	// The newer fields are optional so that worlds saved by older versions still load.
	public static final Codec<PlayerQuests> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Quest.CODEC.listOf().fieldOf("quests").forGetter((PlayerQuests p) -> p.quests),
			Codec.INT.optionalFieldOf("skip_tokens", 0).forGetter((PlayerQuests p) -> p.skipTokens),
			Codec.INT.optionalFieldOf("token_ticks", 0).forGetter((PlayerQuests p) -> p.tokenTicks),
			Codec.INT.optionalFieldOf("completed", 0).forGetter((PlayerQuests p) -> p.completed),
			Codec.INT.listOf().optionalFieldOf("claimed_milestones", List.of()).forGetter((PlayerQuests p) -> p.claimedMilestones),
			Codec.BOOL.optionalFieldOf("messages", true).forGetter((PlayerQuests p) -> p.messages)
	).apply(instance, PlayerQuests::new));
}

package com.maximquest.data;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import com.maximquest.quest.Quest;

public final class PlayerQuests {
	public final List<Quest> quests = new ArrayList<>();
	public long rerollReadyAt;

	public PlayerQuests() {
	}

	private PlayerQuests(List<Quest> quests, long rerollReadyAt) {
		this.quests.addAll(quests);
		this.rerollReadyAt = rerollReadyAt;
	}

	public static final Codec<PlayerQuests> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Quest.CODEC.listOf().fieldOf("quests").forGetter((PlayerQuests p) -> p.quests),
			Codec.LONG.fieldOf("reroll_ready_at").forGetter((PlayerQuests p) -> p.rerollReadyAt)
	).apply(instance, PlayerQuests::new));
}

package com.maximquest.quest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

/** Pinned quests, shown as one boss bar each at the top of the screen. */
public final class PinnedBars {
	private PinnedBars() {
	}

	private static final Map<UUID, Map<UUID, ServerBossEvent>> BARS = new HashMap<>();

	static void update(ServerPlayer player, List<Quest> quests) {
		Map<UUID, ServerBossEvent> bars = BARS.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
		Set<UUID> keep = new HashSet<>();

		for (Quest quest : quests) {
			if (!quest.pinned) continue;
			keep.add(quest.id);
			int progress = QuestManager.shown(player, quest);
			boolean done = progress >= quest.amount;
			Component name = Component.literal(QuestManager.title(quest) + "  "
					+ (done ? "Done! /quests" : progress + "/" + quest.amount));
			ServerBossEvent bar = bars.computeIfAbsent(quest.id, id -> new ServerBossEvent(
					UUID.randomUUID(), name, color(quest.rarity), BossEvent.BossBarOverlay.PROGRESS));
			bar.setName(name);
			bar.setProgress(Math.min(1f, (float) progress / quest.amount));
			bar.addPlayer(player);
		}

		bars.entrySet().removeIf(entry -> {
			if (keep.contains(entry.getKey())) return false;
			entry.getValue().removeAllPlayers();
			return true;
		});
	}

	public static void clear(UUID playerId) {
		Map<UUID, ServerBossEvent> bars = BARS.remove(playerId);
		if (bars != null) bars.values().forEach(ServerBossEvent::removeAllPlayers);
	}

	private static BossEvent.BossBarColor color(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> BossEvent.BossBarColor.WHITE;
			case UNCOMMON -> BossEvent.BossBarColor.GREEN;
			case RARE -> BossEvent.BossBarColor.BLUE;
			case EPIC -> BossEvent.BossBarColor.PURPLE;
			case LEGENDARY -> BossEvent.BossBarColor.YELLOW;
			case MYTHIC -> BossEvent.BossBarColor.PINK;
		};
	}
}

package com.maximquest.quest;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import com.maximquest.Stacks;
import com.maximquest.data.ModState;
import com.maximquest.data.PlayerQuests;
import com.maximquest.market.GuiMenu;

public final class QuestManager {
	private QuestManager() {
	}

	static final int ACTION_PIN = 0;
	static final int ACTION_CLAIM = 1;
	static final int ACTION_REROLL = 2;

	private static final int BOARD_SIZE = 8;
	private static final int MAX_PINNED = 5;
	private static final long REROLL_COOLDOWN_MS = 5 * 60 * 1000L;
	private static final Random RANDOM = new Random();
	private static int ticks;

	private static ModState state(ServerPlayer player) {
		return ModState.get(player.level().getServer());
	}

	static PlayerQuests board(ServerPlayer player) {
		ModState state = state(player);
		PlayerQuests data = state.players.computeIfAbsent(player.getUUID(), id -> new PlayerQuests());
		while (data.quests.size() < BOARD_SIZE) {
			data.quests.add(QuestPool.generate(RANDOM, taken(data)));
			state.setDirty();
		}
		return data;
	}

	private static Set<String> taken(PlayerQuests data) {
		Set<String> taken = new HashSet<>();
		for (Quest quest : data.quests) taken.add(quest.type + quest.target);
		return taken;
	}

	private static Quest find(PlayerQuests data, UUID questId) {
		for (Quest quest : data.quests) {
			if (quest.id.equals(questId)) return quest;
		}
		return null;
	}

	private static void advance(ServerPlayer player, QuestType type, String target, int amount) {
		for (Quest quest : board(player).quests) {
			if (quest.type == type && quest.target.equals(target) && quest.progress < quest.amount) {
				quest.progress = Math.min(quest.amount, quest.progress + amount);
				state(player).setDirty();
			}
		}
	}

	/** Called for every statistic the game awards: covers crafting and kills. */
	public static void onStat(ServerPlayer player, Stat<?> stat, int amount) {
		if (amount <= 0) return;
		Object value = stat.getValue();
		if ((Object) stat.getType() == Stats.ITEM_CRAFTED && value instanceof Item item) {
			advance(player, QuestType.CRAFT, Stacks.id(item), amount);
		} else if ((Object) stat.getType() == Stats.ENTITY_KILLED && value instanceof EntityType<?> entity) {
			advance(player, QuestType.KILL, BuiltInRegistries.ENTITY_TYPE.getKey(entity).toString(), amount);
		}
	}

	public static void onBlockPlaced(ServerLevel level, BlockPos pos) {
		BlockState placed = level.getBlockState(pos);
		if (!QuestPool.isTrackedBlock(BuiltInRegistries.BLOCK.getKey(placed.getBlock()).toString())) return;
		ModState state = ModState.get(level.getServer());
		Set<Long> set = state.placedIn(level.dimension().identifier().toString());
		set.add(pos.asLong());
		// Two-block-tall flowers: remember the top half too.
		if (level.getBlockState(pos.above()).is(placed.getBlock())) set.add(pos.above().asLong());
		state.setDirty();
	}

	public static void onBlockBroken(ServerPlayer player, BlockPos pos, BlockState block) {
		String id = BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString();
		if (!QuestPool.isTrackedBlock(id)) return;

		ModState state = state(player);
		Set<Long> placed = state.placedIn(player.level().dimension().identifier().toString());
		if (placed.remove(pos.asLong())) {
			state.setDirty();
			return; // Placed by a player, so it doesn't count.
		}
		if (player.isCreative()) return;
		if (block.requiresCorrectToolForDrops() && !player.hasCorrectToolForDrops(block)) return;

		advance(player, QuestType.MINE, id, 1);
		advance(player, QuestType.FORAGE, id, 1);
	}

	public static void onJoin(ServerPlayer player) {
		board(player);
	}

	public static void tick(MinecraftServer server) {
		if (++ticks % 10 != 0) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			update(player);
			if (player.containerMenu instanceof GuiMenu menu && menu.refresh != null) menu.refresh.run();
		}
	}

	/** Recalculates inventory-based progress, announces completions and updates the pinned bars. */
	static void update(ServerPlayer player) {
		PlayerQuests data = board(player);
		for (Quest quest : data.quests) {
			if (quest.type == QuestType.COLLECT) {
				int progress = Math.min(quest.amount,
						Stacks.countPlain(player.getInventory(), Stacks.item(quest.target)));
				if (progress != quest.progress) {
					quest.progress = progress;
					state(player).setDirty();
				}
			}
			if (quest.progress >= quest.amount && !quest.announced) {
				quest.announced = true;
				state(player).setDirty();
				player.sendSystemMessage(Component.literal("Quest complete! Type /quests to claim it.")
						.withStyle(ChatFormatting.GREEN));
				player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
			}
		}
		PinnedBars.update(player, data.quests);
	}

	static String title(Quest quest) {
		String target = quest.type == QuestType.KILL
				? BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(quest.target))
						.map(entity -> ((EntityType<?>) entity).getDescription().getString())
						.orElse(quest.target)
				: Stacks.name(quest.target);
		return quest.type.verb + " " + quest.amount + " " + target;
	}

	public static void handleAction(ServerPlayer player, int action, UUID questId) {
		PlayerQuests data = board(player);
		Quest quest = find(data, questId);
		if (quest == null) return;

		switch (action) {
			case ACTION_PIN -> {
				long pinned = data.quests.stream().filter(q -> q.pinned).count();
				if (!quest.pinned && pinned >= MAX_PINNED) {
					player.sendSystemMessage(Component.literal("You can pin at most " + MAX_PINNED + " quests.")
							.withStyle(ChatFormatting.RED));
				} else {
					quest.pinned = !quest.pinned;
				}
			}
			case ACTION_CLAIM -> claim(player, data, quest);
			case ACTION_REROLL -> {
				if (System.currentTimeMillis() >= data.rerollReadyAt) {
					data.rerollReadyAt = System.currentTimeMillis() + REROLL_COOLDOWN_MS;
					replace(data, quest);
				}
			}
			default -> {
			}
		}
		state(player).setDirty();
		update(player);
	}

	private static void replace(PlayerQuests data, Quest quest) {
		int index = data.quests.indexOf(quest);
		data.quests.set(index, QuestPool.generate(RANDOM, taken(data)));
	}

	private static void claim(ServerPlayer player, PlayerQuests data, Quest quest) {
		if (quest.progress < quest.amount) return;

		if (quest.type.consumesItems()) {
			Item item = Stacks.item(quest.target);
			if (Stacks.countPlain(player.getInventory(), item) < quest.amount) {
				player.sendSystemMessage(Component.literal("You need " + quest.amount + " x " + Stacks.name(quest.target)
						+ " (unenchanted, undamaged) in your inventory.").withStyle(ChatFormatting.RED));
				return;
			}
			Stacks.removePlain(player.getInventory(), item, quest.amount);
		}

		if (quest.xp > 0) {
			player.giveExperiencePoints(quest.xp);
		} else {
			ModState state = state(player);
			for (ItemStack stack : Stacks.split(Stacks.item(quest.rewardItem), quest.rewardCount)) {
				ItemStack rest = Stacks.insert(player.getInventory(), stack);
				if (!rest.isEmpty()) {
					state.addToBin(player.getUUID(), rest);
					player.sendSystemMessage(Component.literal("Inventory full: the rest is waiting under /ah > Claim.")
							.withStyle(ChatFormatting.YELLOW));
				}
			}
		}

		player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 1f);
		replace(data, quest);
	}

	public static void debugComplete(ServerPlayer player) {
		for (Quest quest : board(player).quests) {
			if (quest.type != QuestType.COLLECT) quest.progress = quest.amount;
		}
		state(player).setDirty();
		update(player);
	}

	public static void debugRefresh(ServerPlayer player) {
		PlayerQuests data = board(player);
		data.quests.clear();
		data.rerollReadyAt = 0;
		state(player).setDirty();
		update(player);
	}
}

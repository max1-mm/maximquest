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
	static final int ACTION_SKIP = 2;
	static final int ACTION_CLAIM_XP = 3;

	private static final int BOARD_SIZE = 8;
	private static final int MAX_PINNED = 5;
	/** Ten minutes of game time. */
	private static final int TOKEN_TICKS = 10 * 60 * 20;
	private static final int UPDATE_EVERY = 10;
	private static final Random RANDOM = new Random();
	private static int ticks;

	private static ModState state(ServerPlayer player) {
		return ModState.get(player.level().getServer());
	}

	static PlayerQuests board(ServerPlayer player) {
		ModState state = state(player);
		PlayerQuests data = state.players.computeIfAbsent(player.getUUID(), id -> new PlayerQuests());
		while (data.quests.size() < BOARD_SIZE) {
			data.quests.add(QuestPool.generate(RANDOM, taken(data), data.completed));
			state.setDirty();
		}
		// Copper rewards were removed; convert any saved by an older version.
		for (Quest quest : data.quests) {
			if (quest.custom && quest.type == QuestType.MINE) QuestPool.track(quest.target);
			if (!quest.custom && quest.rewardItem.equals("minecraft:copper_ingot")) {
				quest.rewardItem = "minecraft:iron_ingot";
				quest.rewardCount = Math.max(1, quest.rewardCount / 2);
				state.setDirty();
			}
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
		if (++ticks % UPDATE_EVERY != 0) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			earnTokens(player);
			update(player);
			if (player.containerMenu instanceof GuiMenu menu && menu.refresh != null) menu.refresh.run();
		}
	}

	private static void earnTokens(ServerPlayer player) {
		PlayerQuests data = board(player);
		data.tokenTicks += UPDATE_EVERY;
		if (data.tokenTicks >= TOKEN_TICKS) {
			data.tokenTicks -= TOKEN_TICKS;
			data.skipTokens++;
			if (data.messages) {
				player.sendSystemMessage(Component.literal("You earned a Skip Token! You now have " + data.skipTokens + ".")
						.withStyle(ChatFormatting.AQUA));
			}
		}
		state(player).setDirty();
	}

	static int secondsToNextToken(PlayerQuests data) {
		return Math.max(0, (TOKEN_TICKS - data.tokenTicks + 19) / 20);
	}

	/**
	 * The progress to display. A craft quest also needs the items in hand to be claimed, so it only
	 * reads as full when it can actually be claimed.
	 */
	static int shown(ServerPlayer player, Quest quest) {
		if (quest.type != QuestType.CRAFT || quest.filled) return quest.progress;
		return Math.min(quest.progress, Stacks.countPlain(player.getInventory(), Stacks.item(quest.target)));
	}

	/** Whether this player wants unprompted notifications. */
	public static boolean wantsMessages(ServerPlayer player) {
		return board(player).messages;
	}

	public static void setMessages(ServerPlayer player, boolean on) {
		board(player).messages = on;
		state(player).setDirty();
		showMessagesSetting(player);
	}

	public static void showMessagesSetting(ServerPlayer player) {
		player.sendSystemMessage(Component.literal("Quest and market notifications are "
				+ (wantsMessages(player) ? "on. Turn them off with /quests messages off"
						: "off. Turn them on with /quests messages on")).withStyle(ChatFormatting.YELLOW));
	}

	static boolean claimable(ServerPlayer player, Quest quest) {
		return quest.progress >= quest.amount && (quest.filled || !quest.type.consumesItems()
				|| Stacks.countPlain(player.getInventory(), Stacks.item(quest.target)) >= quest.amount);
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
			if (shown(player, quest) >= quest.amount && !quest.announced) {
				quest.announced = true;
				state(player).setDirty();
				if (data.messages) {
					player.sendSystemMessage(Component.literal("Quest: " + quest.amount + " x " + targetName(quest)
							+ " " + quest.type.past + " completed!").withStyle(ChatFormatting.GREEN));
					player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
				}
			}
		}
		PinnedBars.update(player, data.quests);
	}

	static String title(Quest quest) {
		return quest.type.verb + " " + quest.amount + " " + targetName(quest);
	}

	private static String targetName(Quest quest) {
		return quest.type == QuestType.KILL
				? BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(quest.target))
						.map(entity -> ((EntityType<?>) entity).getDescription().getString())
						.orElse(quest.target)
				: Stacks.name(quest.target);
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
			case ACTION_CLAIM -> claim(player, data, quest, false);
			case ACTION_CLAIM_XP -> claim(player, data, quest, true);
			case ACTION_SKIP -> {
				// Never spend a token on a quest that is ready to claim.
				if (data.skipTokens > 0 && !claimable(player, quest)) {
					data.skipTokens--;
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
		data.quests.set(index, QuestPool.generate(RANDOM, taken(data), data.completed));
	}

	private static void claim(ServerPlayer player, PlayerQuests data, Quest quest, boolean takeXp) {
		if (quest.progress < quest.amount) return;
		// Quests saved by an older build only have one of the two rewards.
		if (takeXp ? quest.xp <= 0 : quest.rewardItem.isEmpty()) return;

		if (quest.type.consumesItems() && !quest.filled) {
			Item item = Stacks.item(quest.target);
			if (Stacks.countPlain(player.getInventory(), item) < quest.amount) {
				player.sendSystemMessage(Component.literal("You need " + quest.amount + " x " + Stacks.name(quest.target)
						+ " (unenchanted, undamaged) in your inventory.").withStyle(ChatFormatting.RED));
				return;
			}
			Stacks.removePlain(player.getInventory(), item, quest.amount);
		}

		if (takeXp) {
			player.giveExperiencePoints(quest.xp);
		} else {
			give(player, quest.rewardItem, quest.rewardCount);
		}

		player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 1f);
		// Custom quests set their own rewards, so they can't be used to farm milestones.
		if (!quest.custom) {
			data.completed++;
			if (data.completed % Milestones.STEP == 0 && data.messages) {
				player.sendSystemMessage(Component.literal("Milestone reached: " + data.completed
						+ " quests! Claim it under /quests > Milestones.").withStyle(ChatFormatting.GOLD));
			}
		}
		replace(data, quest);
	}

	static void createCustom(ServerPlayer player, UUID replaced, QuestType type, String target, int amount,
			String rewardItem, int rewardCount, int xp) {
		PlayerQuests data = board(player);
		Quest old = find(data, replaced);
		if (old == null) return;
		if (type == QuestType.MINE) QuestPool.track(target);
		data.quests.set(data.quests.indexOf(old), new Quest(UUID.randomUUID(), type, target, amount, Rarity.COMMON, 1,
				rewardItem, rewardCount, xp, 0, old.pinned, false, true));
		state(player).setDirty();
		update(player);
	}

	/** Gives items, holding anything that doesn't fit in the auction house escrow. */
	private static void give(ServerPlayer player, String itemId, int count) {
		for (ItemStack stack : Stacks.split(Stacks.item(itemId), count)) {
			ItemStack rest = Stacks.insert(player.getInventory(), stack);
			if (!rest.isEmpty()) {
				state(player).addToBin(player.getUUID(), rest);
				player.sendSystemMessage(Component.literal("Inventory full: the rest is waiting under /ah > Claim.")
						.withStyle(ChatFormatting.YELLOW));
			}
		}
	}

	static void claimMilestone(ServerPlayer player, int tier) {
		PlayerQuests data = board(player);
		if (tier < 1 || data.completed / Milestones.STEP < tier || data.claimedMilestones.contains(tier)) return;
		data.claimedMilestones.add(tier);
		state(player).setDirty();

		Milestones.Reward reward = Milestones.reward(tier);
		for (Milestones.Item item : reward.items()) give(player, item.id(), item.count());
		player.giveExperiencePoints(reward.xp());
		player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1f);
	}

	public static void debugComplete(ServerPlayer player) {
		for (Quest quest : board(player).quests) {
			if (quest.type == QuestType.COLLECT) continue;
			quest.progress = quest.amount;
			quest.filled = true;
		}
		state(player).setDirty();
		update(player);
	}

	public static void debugRefresh(ServerPlayer player) {
		PlayerQuests data = board(player);
		data.quests.clear();
		state(player).setDirty();
		update(player);
	}

	public static void debugSetCompleted(ServerPlayer player, int amount) {
		board(player).completed = amount;
		state(player).setDirty();
		player.sendSystemMessage(Component.literal("Completed quests set to " + amount + "."));
	}

	public static void debugSetTokens(ServerPlayer player, int amount) {
		board(player).skipTokens = amount;
		state(player).setDirty();
		player.sendSystemMessage(Component.literal("Skip Tokens set to " + amount + "."));
	}
}

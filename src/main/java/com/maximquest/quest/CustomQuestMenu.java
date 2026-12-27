package com.maximquest.quest;

import static com.maximquest.market.GuiMenu.icon;
import static com.maximquest.market.GuiMenu.text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.maximquest.Stacks;
import com.maximquest.data.PlayerQuests;
import com.maximquest.market.AuctionMenus;
import com.maximquest.market.GuiMenu;
import com.maximquest.market.ItemPicker;

/** /quests custom: build your own quest and put it in place of one on your board. */
public final class CustomQuestMenu {
	private CustomQuestMenu() {
	}

	private static final class Draft {
		UUID replaces;
		QuestType type = QuestType.CRAFT;
		String target = "";
		int amount = 1;
		String rewardItem = "";
		int rewardCount = 1;
		int xp;
	}

	private static final String EGG = "_spawn_egg";
	private static final List<QuestType> TYPES = List.of(QuestType.CRAFT, QuestType.MINE, QuestType.COLLECT, QuestType.KILL);
	private static final Map<UUID, Draft> DRAFTS = new HashMap<>();

	public static void open(ServerPlayer player) {
		Draft draft = DRAFTS.computeIfAbsent(player.getUUID(), id -> new Draft());
		GuiMenu.open(player, "Create a Quest", 6, menu -> paint(player, menu, draft));
	}

	public static void forget(UUID playerId) {
		DRAFTS.remove(playerId);
	}

	private static void paint(ServerPlayer player, GuiMenu menu, Draft draft) {
		PlayerQuests data = QuestManager.board(player);
		if (data.quests.stream().noneMatch(quest -> quest.id.equals(draft.replaces))) draft.replaces = null;
		menu.clear();
		menu.set(4, icon("minecraft:book", text("Custom quest", ChatFormatting.GOLD),
				text("1. Pick the quest to replace", ChatFormatting.GRAY),
				text("2. Set the objective", ChatFormatting.GRAY),
				text("3. Set an item reward, XP reward or both", ChatFormatting.GRAY),
				text("Custom quests don't count towards milestones", ChatFormatting.DARK_GRAY)));

		for (int i = 0; i < data.quests.size() && i < 8; i++) {
			Quest quest = data.quests.get(i);
			boolean selected = quest.id.equals(draft.replaces);
			ItemStack stack = icon(selected ? "minecraft:writable_book" : "minecraft:paper",
					text("Quest " + (i + 1) + ": " + QuestManager.title(quest),
							selected ? ChatFormatting.GREEN : ChatFormatting.WHITE),
					text("Progress " + QuestManager.shown(player, quest) + "/" + quest.amount, ChatFormatting.GRAY),
					text(selected ? "Will be replaced" : "Click to replace this one", ChatFormatting.YELLOW));
			if (selected) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			menu.set(10 + i, stack, click -> {
				draft.replaces = quest.id;
				paint(player, menu, draft);
			});
		}

		// ---- objective
		String typeIcon = switch (draft.type) {
			case MINE, FORAGE -> "minecraft:iron_pickaxe";
			case COLLECT -> "minecraft:chest";
			case KILL -> "minecraft:iron_sword";
			case CRAFT -> "minecraft:crafting_table";
		};
		menu.set(29, icon(typeIcon, text("Type: " + draft.type.verb, ChatFormatting.AQUA),
				text("Click to change", ChatFormatting.GRAY),
				text("Mining only counts in survival", ChatFormatting.DARK_GRAY)), click -> {
			draft.type = TYPES.get((TYPES.indexOf(draft.type) + 1) % TYPES.size());
			draft.target = "";
			paint(player, menu, draft);
		});

		boolean kill = draft.type == QuestType.KILL;
		ItemStack target = draft.target.isEmpty()
				? icon("minecraft:item_frame", text("Choose a target", ChatFormatting.AQUA),
						text(kill ? "Pick the mob's spawn egg" : "Click to choose", ChatFormatting.GRAY))
				: icon(kill ? draft.target + EGG : draft.target,
						text("Target: " + targetName(draft), ChatFormatting.AQUA),
						text("Click to change", ChatFormatting.GRAY));
		menu.set(31, target, click -> AuctionMenus.later(() ->
				ItemPicker.choose(player, draft.type == QuestType.KILL ? "spawn_egg" : "", item -> {
					setTarget(player, draft, item);
					open(player);
				})));

		int maxAmount = draft.type.consumesItems() && !draft.target.isEmpty()
				? 36 * new ItemStack(Stacks.item(draft.target)).getMaxStackSize()
				: 10000;
		draft.amount = clamp(draft.amount, 1, maxAmount);
		menu.set(33, icon("minecraft:clock", text("Amount: " + draft.amount, ChatFormatting.AQUA),
				text("Click +1, right-click -1", ChatFormatting.GRAY),
				text("Hold Shift for 10", ChatFormatting.GRAY)), click -> {
			draft.amount = clamp(draft.amount + step(click, 1, 10), 1, maxAmount);
			paint(player, menu, draft);
		});

		// ---- reward
		ItemStack reward = draft.rewardItem.isEmpty()
				? icon("minecraft:item_frame", text("Item reward: none", ChatFormatting.GOLD),
						text("Click to choose", ChatFormatting.GRAY))
				: icon(draft.rewardItem, text("Item reward: " + Stacks.name(draft.rewardItem), ChatFormatting.GOLD),
						text("Click to change", ChatFormatting.GRAY),
						text("Shift-click to remove", ChatFormatting.GRAY));
		menu.set(38, reward, click -> {
			if (click.shift()) {
				draft.rewardItem = "";
				paint(player, menu, draft);
				return;
			}
			AuctionMenus.later(() -> ItemPicker.choose(player, "", item -> {
				if (item != Items.AIR) draft.rewardItem = Stacks.id(item);
				open(player);
			}));
		});

		int maxCount = draft.rewardItem.isEmpty() ? 64
				: 36 * new ItemStack(Stacks.item(draft.rewardItem)).getMaxStackSize();
		draft.rewardCount = clamp(draft.rewardCount, 1, maxCount);
		menu.set(40, icon("minecraft:hopper", text("Item count: " + draft.rewardCount, ChatFormatting.GOLD),
				text("Click +1, right-click -1", ChatFormatting.GRAY),
				text("Hold Shift for 10", ChatFormatting.GRAY)), click -> {
			draft.rewardCount = clamp(draft.rewardCount + step(click, 1, 10), 1, maxCount);
			paint(player, menu, draft);
		});

		menu.set(42, icon("minecraft:experience_bottle", text("XP reward: " + draft.xp, ChatFormatting.GREEN),
				text("Click +10, right-click -10", ChatFormatting.GRAY),
				text("Hold Shift for 100", ChatFormatting.GRAY)), click -> {
			draft.xp = clamp(draft.xp + step(click, 10, 100), 0, 100000);
			paint(player, menu, draft);
		});

		// ---- back and create
		menu.set(45, icon("minecraft:arrow", text("Back to Quests", ChatFormatting.GREEN)),
				click -> AuctionMenus.later(() -> QuestBoard.open(player)));

		List<Component> missing = new ArrayList<>();
		if (draft.replaces == null) missing.add(text("Pick a quest to replace", ChatFormatting.GRAY));
		if (draft.target.isEmpty()) missing.add(text("Choose a target", ChatFormatting.GRAY));
		if (draft.rewardItem.isEmpty() && draft.xp == 0) missing.add(text("Set a reward", ChatFormatting.GRAY));
		if (!missing.isEmpty()) {
			menu.set(49, icon("minecraft:gray_dye", text("Not ready yet", ChatFormatting.RED),
					missing.toArray(Component[]::new)));
		} else {
			menu.set(49, icon("minecraft:lime_dye", text("Create quest", ChatFormatting.GREEN)), click -> {
				QuestManager.createCustom(player, draft.replaces, draft.type, draft.target, draft.amount,
						draft.rewardItem, draft.rewardItem.isEmpty() ? 0 : draft.rewardCount, draft.xp);
				DRAFTS.remove(player.getUUID());
				AuctionMenus.later(() -> QuestBoard.open(player));
			});
		}
		menu.fillEmpty();
	}

	private static void setTarget(ServerPlayer player, Draft draft, Item item) {
		if (item == Items.AIR) return;
		String id = Stacks.id(item);
		if (draft.type == QuestType.KILL) {
			String mob = id.endsWith(EGG) ? id.substring(0, id.length() - EGG.length()) : "";
			if (mob.isEmpty() || BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(mob)).isEmpty()) {
				warn(player, "Pick a spawn egg for the mob you want.");
				return;
			}
			draft.target = mob;
		} else if (draft.type == QuestType.MINE) {
			// The block must share the item's id so it can be named and recognised when broken.
			if (!(item instanceof BlockItem block)
					|| !BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString().equals(id)) {
				warn(player, "Pick a block that can be mined.");
				return;
			}
			draft.target = id;
		} else {
			draft.target = id;
		}
	}

	private static String targetName(Draft draft) {
		return draft.type == QuestType.KILL
				? BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(draft.target))
						.map(entity -> ((net.minecraft.world.entity.EntityType<?>) entity).getDescription().getString())
						.orElse(draft.target)
				: Stacks.name(draft.target);
	}

	private static void warn(ServerPlayer player, String message) {
		player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.RED));
	}

	private static int step(GuiMenu.Click click, int small, int big) {
		return (click.right() ? -1 : 1) * (click.shift() ? big : small);
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}

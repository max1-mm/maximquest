package com.maximquest.quest;

import static com.maximquest.market.GuiMenu.icon;
import static com.maximquest.market.GuiMenu.text;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import com.maximquest.Stacks;
import com.maximquest.data.PlayerQuests;
import com.maximquest.market.AuctionMenus;
import com.maximquest.market.GuiMenu;

/** The quest board, drawn as a chest menu so players need nothing installed. */
public final class QuestBoard {
	private QuestBoard() {
	}

	public static void open(ServerPlayer player) {
		QuestManager.update(player);
		GuiMenu.open(player, "Quest Board", 6, menu -> {
			menu.refresh = () -> paint(player, menu);
			paint(player, menu);
		});
	}

	private static void paint(ServerPlayer player, GuiMenu menu) {
		PlayerQuests data = QuestManager.board(player);
		menu.clear();
		menu.set(4, icon("minecraft:book", text("How it works", ChatFormatting.GOLD),
				text("Click a quest to pin or unpin it", ChatFormatting.GRAY),
				text("Use the button under it to claim or skip", ChatFormatting.GRAY),
				text("Skipping uses a Skip Token", ChatFormatting.GRAY),
				text("Claiming lets you pick items or XP", ChatFormatting.GRAY)));

		for (int i = 0; i < data.quests.size() && i < 8; i++) {
			Quest quest = data.quests.get(i);
			int slot = (1 + (i / 4) * 2) * 9 + 1 + (i % 4) * 2;
			menu.set(slot, questIcon(player, quest), click -> act(player, menu, QuestManager.ACTION_PIN, quest));
			button(player, menu, slot + 9, data, quest);
		}

		ItemStack tokens = icon("minecraft:sunflower", text("Skip Tokens: " + data.skipTokens, ChatFormatting.AQUA),
				text("Next token in " + time(QuestManager.secondsToNextToken(data)), ChatFormatting.GRAY),
				text("You earn one every 10 minutes in the world", ChatFormatting.GRAY));
		tokens.setCount(Math.max(1, Math.min(data.skipTokens, tokens.getMaxStackSize())));
		menu.set(47, tokens);

		int reached = data.completed / Milestones.STEP;
		long waiting = reached - data.claimedMilestones.stream().filter(tier -> tier <= reached).count();
		ItemStack milestones = icon("minecraft:diamond", text("Milestones", ChatFormatting.GOLD),
				text("Quests completed: " + data.completed, ChatFormatting.GRAY),
				text("Next milestone in " + (Milestones.STEP - data.completed % Milestones.STEP), ChatFormatting.GRAY),
				text(waiting > 0 ? waiting + " reward(s) to claim!" : "Click to view",
						waiting > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
		if (waiting > 0) milestones.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		menu.set(51, milestones, click -> AuctionMenus.later(() -> openMilestones(player)));
		menu.fillEmpty();
	}

	private static void act(ServerPlayer player, GuiMenu menu, int action, Quest quest) {
		QuestManager.handleAction(player, action, quest.id);
		paint(player, menu);
	}

	private static String time(int seconds) {
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	private static void button(ServerPlayer player, GuiMenu menu, int slot, PlayerQuests data, Quest quest) {
		boolean hasToken = data.skipTokens > 0;
		if (quest.progress >= quest.amount) {
			if (QuestManager.claimable(player, quest)) {
				// Switch screens on the next tick, not in the middle of this click.
				menu.set(slot, icon("minecraft:lime_dye", text("Claim reward", ChatFormatting.GREEN)),
						click -> AuctionMenus.later(() -> openRewards(player, quest)));
			} else {
				menu.set(slot, icon("minecraft:gray_dye",
								text("Need " + quest.amount + " x " + Stacks.name(quest.target) + " in your inventory",
										ChatFormatting.RED),
								text(hasToken ? "Right-click to skip (1 token)" : "No Skip Tokens", ChatFormatting.GRAY)),
						click -> {
							if (click.right()) act(player, menu, QuestManager.ACTION_SKIP, quest);
						});
			}
			return;
		}
		if (hasToken) {
			menu.set(slot, icon("minecraft:compass", text("Skip quest", ChatFormatting.YELLOW),
							text("Uses 1 of your " + data.skipTokens + " Skip Tokens", ChatFormatting.GRAY)),
					click -> act(player, menu, QuestManager.ACTION_SKIP, quest));
		} else {
			menu.set(slot, icon("minecraft:clock", text("No Skip Tokens", ChatFormatting.GRAY),
					text("Next token in " + time(QuestManager.secondsToNextToken(data)), ChatFormatting.GRAY)));
		}
	}

	// ------------------------------------------------------------------ milestones

	private static final int TIERS_PER_PAGE = 7;

	private static void openMilestones(ServerPlayer player) {
		PlayerQuests data = QuestManager.board(player);
		// Start on the page holding the first reward not yet claimed.
		int first = 1;
		while (data.claimedMilestones.contains(first)) first++;
		int page = (first - 1) / TIERS_PER_PAGE;
		GuiMenu.open(player, "Quest Milestones", 6, menu -> paintMilestones(player, menu, page));
	}

	private static void paintMilestones(ServerPlayer player, GuiMenu menu, int page) {
		PlayerQuests data = QuestManager.board(player);
		menu.refresh = () -> paintMilestones(player, menu, page);
		menu.clear();

		List<Component> summary = new ArrayList<>();
		summary.add(text("Next milestone in " + (Milestones.STEP - data.completed % Milestones.STEP), ChatFormatting.GRAY));
		summary.add(text("Your odds for new quests:", ChatFormatting.GRAY));
		for (Rarity rarity : Rarity.values()) {
			summary.add(Component.literal(String.format("  %s %.1f%%", rarity.label, QuestPool.chance(rarity, data.completed)))
					.withStyle(style -> style.withColor(rarity.hudColor & 0xFFFFFF)));
		}
		summary.add(text("Odds improve until " + QuestPool.RARITY_CAP + " quests", ChatFormatting.DARK_GRAY));
		menu.set(4, icon("minecraft:book", text("Quests completed: " + data.completed, ChatFormatting.GOLD),
				summary.toArray(Component[]::new)));

		// One column per tier: the reward, the timeline, then the claim button.
		for (int i = 0; i < TIERS_PER_PAGE; i++) {
			int tier = page * TIERS_PER_PAGE + i + 1;
			int column = 1 + i;
			int needed = tier * Milestones.STEP;
			boolean reached = data.completed >= needed;
			boolean claimed = data.claimedMilestones.contains(tier);
			Milestones.Reward reward = Milestones.reward(tier);

			List<Component> lines = new ArrayList<>();
			for (Milestones.Item item : reward.items()) {
				lines.add(text(item.count() + " x " + Stacks.name(item.id()), ChatFormatting.GOLD));
			}
			lines.add(text(reward.xp() + " XP points", ChatFormatting.GREEN));
			Milestones.Item main = reward.items().get(0);
			ItemStack preview = icon(main.id(), text("Milestone " + tier + ": " + needed + " quests", ChatFormatting.YELLOW),
					lines.toArray(Component[]::new));
			preview.setCount(Math.max(1, Math.min(main.count(), preview.getMaxStackSize())));
			menu.set(9 + column, preview);

			menu.set(18 + column, icon(reached ? "minecraft:lime_stained_glass_pane" : "minecraft:gray_stained_glass_pane",
					text(needed + " quests", reached ? ChatFormatting.GREEN : ChatFormatting.GRAY)));

			if (claimed) {
				menu.set(27 + column, icon("minecraft:light_gray_dye", text("Claimed", ChatFormatting.GRAY)));
			} else if (reached) {
				menu.set(27 + column, icon("minecraft:lime_dye", text("Claim reward", ChatFormatting.GREEN)), click -> {
					QuestManager.claimMilestone(player, tier);
					paintMilestones(player, menu, page);
				});
			} else {
				menu.set(27 + column, icon("minecraft:red_dye",
						text((needed - data.completed) + " more quests", ChatFormatting.RED)));
			}
		}

		menu.set(45, icon("minecraft:arrow", text("Back to Quests", ChatFormatting.GREEN)),
				click -> AuctionMenus.later(() -> open(player)));
		if (page > 0) {
			menu.set(48, icon("minecraft:arrow", text("Earlier Milestones", ChatFormatting.GREEN)),
					click -> paintMilestones(player, menu, page - 1));
		}
		menu.set(50, icon("minecraft:arrow", text("Later Milestones", ChatFormatting.GREEN)),
				click -> paintMilestones(player, menu, page + 1));
		menu.fillEmpty();
	}

	/** The choice between the item reward and the XP reward. */
	private static void openRewards(ServerPlayer player, Quest quest) {
		GuiMenu.open(player, "Choose your reward", 3, menu -> {
			if (!quest.rewardItem.isEmpty()) {
				ItemStack items = icon(quest.rewardItem,
						text(quest.rewardCount + " x " + Stacks.name(quest.rewardItem), ChatFormatting.GOLD),
						text("Click to take the items", ChatFormatting.YELLOW));
				items.setCount(Math.max(1, Math.min(quest.rewardCount, items.getMaxStackSize())));
				menu.set(11, items, click -> take(player, quest, QuestManager.ACTION_CLAIM));
			}
			if (quest.xp > 0) {
				menu.set(15, icon("minecraft:experience_bottle",
								text(quest.xp + " XP points", ChatFormatting.GREEN),
								text("Click to take the XP", ChatFormatting.YELLOW)),
						click -> take(player, quest, QuestManager.ACTION_CLAIM_XP));
			}
			menu.set(22, icon("minecraft:arrow", text("Go Back", ChatFormatting.GREEN)),
					click -> AuctionMenus.later(() -> open(player)));
			menu.fillEmpty();
		});
	}

	private static void take(ServerPlayer player, Quest quest, int action) {
		QuestManager.handleAction(player, action, quest.id);
		AuctionMenus.later(() -> open(player));
	}

	private static ItemStack questIcon(ServerPlayer player, Quest quest) {
		String id = quest.target;
		if (quest.type == QuestType.KILL) {
			id = switch (quest.target) {
				case "minecraft:ender_dragon" -> "minecraft:dragon_head";
				case "minecraft:wither" -> "minecraft:wither_skeleton_skull";
				case "minecraft:warden" -> "minecraft:sculk_shrieker";
				default -> quest.target + "_spawn_egg";
			};
		}
		if (new ItemStack(Stacks.item(id)).isEmpty()) id = "minecraft:iron_sword";

		int progress = QuestManager.shown(player, quest);
		int filled = (int) (10L * progress / quest.amount);
		List<String> rewards = new ArrayList<>();
		if (!quest.rewardItem.isEmpty()) rewards.add(quest.rewardCount + " x " + Stacks.name(quest.rewardItem));
		if (quest.xp > 0) rewards.add(quest.xp + " XP");
		List<Component> lines = List.of(
				text(quest.custom ? "Custom quest"
								: quest.rarity.label + "  " + "★".repeat(quest.difficulty) + "☆".repeat(6 - quest.difficulty),
						ChatFormatting.GRAY),
				text("■".repeat(filled) + "□".repeat(10 - filled) + " " + progress + "/" + quest.amount,
						ChatFormatting.GREEN),
				text("Reward: " + String.join(" or ", rewards), ChatFormatting.GOLD),
				text(quest.pinned ? "Pinned. Click to unpin" : "Click to pin", ChatFormatting.YELLOW));

		Component name = Component.literal(QuestManager.title(quest))
				.withStyle(style -> style.withColor(quest.custom ? 0x55FFFF : quest.rarity.hudColor & 0xFFFFFF));
		ItemStack stack = icon(id, name, lines.toArray(Component[]::new));
		if (quest.pinned) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}
}

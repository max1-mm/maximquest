package com.maximquest.quest;

import static com.maximquest.market.GuiMenu.icon;
import static com.maximquest.market.GuiMenu.text;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import com.maximquest.Stacks;
import com.maximquest.data.PlayerQuests;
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
				text("Use the button under it to claim or reroll", ChatFormatting.GRAY)));

		for (int i = 0; i < data.quests.size() && i < 8; i++) {
			Quest quest = data.quests.get(i);
			int slot = (1 + (i / 4) * 2) * 9 + 1 + (i % 4) * 2;
			menu.set(slot, questIcon(quest), click -> act(player, menu, QuestManager.ACTION_PIN, quest));
			button(player, menu, slot + 9, data, quest);
		}
		menu.fillEmpty();
	}

	private static void act(ServerPlayer player, GuiMenu menu, int action, Quest quest) {
		QuestManager.handleAction(player, action, quest.id);
		paint(player, menu);
	}

	private static void button(ServerPlayer player, GuiMenu menu, int slot, PlayerQuests data, Quest quest) {
		if (quest.progress >= quest.amount) {
			boolean ready = !quest.type.consumesItems()
					|| Stacks.countPlain(player.getInventory(), Stacks.item(quest.target)) >= quest.amount;
			menu.set(slot, ready
							? icon("minecraft:lime_dye", text("Claim reward", ChatFormatting.GREEN))
							: icon("minecraft:gray_dye", text("Need the items in your inventory", ChatFormatting.RED)),
					click -> act(player, menu, QuestManager.ACTION_CLAIM, quest));
			return;
		}
		long wait = Math.max(0, (data.rerollReadyAt - System.currentTimeMillis() + 999) / 1000);
		if (wait > 0) {
			menu.set(slot, icon("minecraft:clock",
					text("Reroll in " + String.format("%d:%02d", wait / 60, wait % 60), ChatFormatting.GRAY)));
		} else {
			menu.set(slot, icon("minecraft:compass", text("Reroll", ChatFormatting.YELLOW),
							text("Swap this quest for a new one", ChatFormatting.GRAY)),
					click -> act(player, menu, QuestManager.ACTION_REROLL, quest));
		}
	}

	private static ItemStack questIcon(Quest quest) {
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

		int filled = (int) (10L * quest.progress / quest.amount);
		String reward = quest.xp > 0 ? quest.xp + " XP points"
				: quest.rewardCount + " x " + Stacks.name(quest.rewardItem);
		List<Component> lines = List.of(
				text(quest.rarity.label + "  " + "★".repeat(quest.difficulty) + "☆".repeat(6 - quest.difficulty),
						ChatFormatting.GRAY),
				text("■".repeat(filled) + "□".repeat(10 - filled) + " " + quest.progress + "/" + quest.amount,
						ChatFormatting.GREEN),
				text("Reward: " + reward, ChatFormatting.GOLD),
				text(quest.pinned ? "Pinned. Click to unpin" : "Click to pin", ChatFormatting.YELLOW));

		Component name = Component.literal(QuestManager.title(quest))
				.withStyle(style -> style.withColor(quest.rarity.hudColor & 0xFFFFFF));
		ItemStack stack = icon(id, name, lines.toArray(Component[]::new));
		if (quest.pinned) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}
}

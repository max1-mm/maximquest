package com.maximquest.market;

import static com.maximquest.market.GuiMenu.icon;
import static com.maximquest.market.GuiMenu.text;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.maximquest.Stacks;

/** A paged, searchable list of every item, drawn as a chest menu. */
public final class ItemPicker {
	private ItemPicker() {
	}

	private static final int PAGE = 45;

	static void open(ServerPlayer player, int purpose, String query) {
		choose(player, query, item -> AuctionMenus.onItemPicked(player, purpose, item));
	}

	/** Lets the player pick any item. Cancelling passes air. */
	public static void choose(ServerPlayer player, String query, Consumer<Item> done) {
		GuiMenu.open(player, query.isEmpty() ? "Select an Item" : "Results: " + query, 6, menu -> {
			paint(player, menu, done, query, 0);
			// Clicking something you already carry is a shortcut for picking it.
			menu.onInventoryClick((slot, click) ->
					pick(done, player.getInventory().getItem(slot).getItem()));
		});
	}

	private static void pick(Consumer<Item> done, Item item) {
		AuctionMenus.later(() -> done.accept(item));
	}

	private static List<Item> matches(String query) {
		String needle = query.toLowerCase(Locale.ROOT).trim();
		return BuiltInRegistries.ITEM.stream()
				.filter(item -> item != Items.AIR)
				.filter(item -> needle.isEmpty()
						|| Stacks.id(item).contains(needle)
						|| Stacks.name(Stacks.id(item)).toLowerCase(Locale.ROOT).contains(needle))
				.toList();
	}

	private static void paint(ServerPlayer player, GuiMenu menu, Consumer<Item> done, String query, int page) {
		List<Item> items = matches(query);
		int pages = Math.max(1, (items.size() + PAGE - 1) / PAGE);
		menu.clear();

		for (int i = 0; i < PAGE && page * PAGE + i < items.size(); i++) {
			Item item = items.get(page * PAGE + i);
			menu.set(i, new ItemStack(item), click -> pick(done, item));
		}

		if (page > 0) {
			menu.set(45, icon("minecraft:arrow", text("Previous Page", ChatFormatting.GREEN)),
					click -> paint(player, menu, done, query, page - 1));
		}
		menu.set(47, icon("minecraft:oak_sign", text("Search by name", ChatFormatting.GREEN),
				text("Or click an item in your inventory", ChatFormatting.GRAY)),
				click -> AuctionMenus.later(() -> openSearch(player, done)));
		menu.set(49, icon("minecraft:barrier", text("Cancel", ChatFormatting.RED),
				text("Page " + (page + 1) + "/" + pages, ChatFormatting.GRAY)),
				click -> pick(done, Items.AIR));
		if (page < pages - 1) {
			menu.set(53, icon("minecraft:arrow", text("Next Page", ChatFormatting.GREEN)),
					click -> paint(player, menu, done, query, page + 1));
		}
		for (int slot = 45; slot < 54; slot++) {
			if (menu.isEmpty(slot)) {
				menu.set(slot, icon("minecraft:black_stained_glass_pane", Component.literal(" ")));
			}
		}
	}

	private static void openSearch(ServerPlayer player, Consumer<Item> done) {
		player.openMenu(new SimpleMenuProvider(
				(containerId, inventory, p) -> new SearchMenu(containerId, inventory, player,
						query -> AuctionMenus.later(() -> choose(player, query, done))),
				Component.literal("Type, then click the right slot")));
	}
}

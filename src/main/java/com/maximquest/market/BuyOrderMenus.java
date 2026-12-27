package com.maximquest.market;

import static com.maximquest.market.GuiMenu.icon;
import static com.maximquest.market.GuiMenu.plain;
import static com.maximquest.market.GuiMenu.text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;

import com.maximquest.Stacks;
import com.maximquest.quest.QuestManager;
import com.maximquest.data.ModState;

/** Creating, filling and cancelling buy orders. */
final class BuyOrderMenus {
	private BuyOrderMenus() {
	}

	private static final class Draft {
		Item item = Items.AIR;
		int count = 1;
		final Map<String, Integer> enchants = new LinkedHashMap<>();
		Item pay = Items.AIR;
		int payCount = 1;
	}

	private static final Map<UUID, Draft> DRAFTS = new HashMap<>();

	private static Draft draft(ServerPlayer player) {
		return DRAFTS.computeIfAbsent(player.getUUID(), id -> new Draft());
	}

	static void forget(UUID playerId) {
		DRAFTS.remove(playerId);
	}

	private static ModState state(ServerPlayer player) {
		return ModState.get(player.level().getServer());
	}

	/** The most of an item that one player could ever hand over at once. */
	private static int maxCount(Item item) {
		if (item == Items.AIR) return AuctionMenus.MAX_PRICE;
		return Math.min(AuctionMenus.MAX_PRICE, new ItemStack(item).getMaxStackSize() * Inventory.INVENTORY_SIZE);
	}

	static void setWanted(ServerPlayer player, Item item) {
		Draft draft = draft(player);
		if (draft.item == item) return;
		draft.item = item;
		draft.enchants.clear();
		draft.count = Math.min(draft.count, maxCount(item));
	}

	// ------------------------------------------------------------------ creating

	static void openCreate(ServerPlayer player) {
		GuiMenu.open(player, "Create Buy Order", 6, menu -> {
			paintCreate(player, menu);
			menu.onInventoryClick((slot, click) -> {
				choosePayment(player, slot);
				paintCreate(player, menu);
			});
		});
	}

	private static void choosePayment(ServerPlayer player, int slot) {
		if (slot < 0 || slot >= Inventory.INVENTORY_SIZE) return;
		ItemStack stack = player.getInventory().getItem(slot);
		if (stack.isEmpty()) return;
		if (!stack.getComponentsPatch().isEmpty()) {
			AuctionMenus.error(player, "Payment items must be unenchanted, undamaged and not renamed.");
			return;
		}
		Draft draft = draft(player);
		draft.pay = stack.getItem();
		draft.payCount = stack.getCount();
	}

	private static void quantityRow(GuiMenu menu, int firstSlot, int value, int max, ItemStack label,
			java.util.function.IntConsumer set) {
		int[] steps = {-64, -10, -1, 0, 1, 10, 64};
		for (int i = 0; i < steps.length; i++) {
			int step = steps[i];
			if (step == 0) {
				label.setCount(Math.max(1, Math.min(value, label.getMaxStackSize())));
				menu.set(firstSlot + i, label);
				continue;
			}
			String pane = step > 0 ? "minecraft:lime_stained_glass_pane" : "minecraft:red_stained_glass_pane";
			menu.set(firstSlot + i,
					icon(pane, text((step > 0 ? "+" : "") + step, step > 0 ? ChatFormatting.GREEN : ChatFormatting.RED)),
					click -> set.accept(Math.max(1, Math.min(max, value + step))));
		}
	}

	private static ItemStack slotIcon(Item item, String emptyName, String hint) {
		if (item == Items.AIR) {
			return icon("minecraft:light_gray_stained_glass_pane", text(emptyName, ChatFormatting.GRAY),
					text(hint, ChatFormatting.YELLOW));
		}
		return icon(Stacks.id(item), text(Stacks.name(Stacks.id(item)), ChatFormatting.WHITE),
				text("Click to change", ChatFormatting.YELLOW));
	}

	private static void paintCreate(ServerPlayer player, GuiMenu menu) {
		Draft draft = draft(player);
		menu.clear();

		menu.set(11, icon("minecraft:oak_sign", text("1. Item You Want", ChatFormatting.YELLOW),
				text("Click the slot below to choose", ChatFormatting.GRAY)));
		menu.set(20, slotIcon(draft.item, "Wanted Slot (empty)", "Click to pick an item"),
				click -> AuctionMenus.pickWanted(player));

		if (draft.item != Items.AIR && !Enchants.applicable(player, draft.item).isEmpty()) {
			List<Component> lines = new ArrayList<>();
			if (draft.enchants.isEmpty()) lines.add(text("None required", ChatFormatting.GRAY));
			draft.enchants.forEach((id, level) -> lines.add(text(Enchants.name(player, id, level), ChatFormatting.AQUA)));
			lines.add(text("Click to choose", ChatFormatting.YELLOW));
			ItemStack button = icon("minecraft:enchanting_table", text("Enchantments (optional)", ChatFormatting.LIGHT_PURPLE),
					lines.toArray(Component[]::new));
			menu.set(22, button, click -> AuctionMenus.later(() -> openEnchants(player)));
		}

		menu.set(15, icon("minecraft:oak_sign", text("3. Your Payment", ChatFormatting.YELLOW),
				text("Click an item in your inventory", ChatFormatting.GRAY),
				text("It is held until the order is filled", ChatFormatting.GRAY)));
		menu.set(24, slotIcon(draft.pay, "Payment Slot (empty)", "Click an item in your inventory"), click -> {
			draft.pay = Items.AIR;
			paintCreate(player, menu);
		});

		// Enchanted orders are for a single item.
		if (!draft.enchants.isEmpty()) {
			draft.count = 1;
			menu.set(31, icon("minecraft:paper", text("2. Quantity Wanted: 1", ChatFormatting.YELLOW),
					text("Enchanted orders are for one item", ChatFormatting.GRAY)));
		} else {
			quantityRow(menu, 28, draft.count, maxCount(draft.item),
					icon("minecraft:paper", text("2. Quantity Wanted: " + draft.count, ChatFormatting.YELLOW)), value -> {
						draft.count = value;
						paintCreate(player, menu);
					});
		}
		quantityRow(menu, 37, draft.payCount, AuctionMenus.MAX_PRICE,
				icon("minecraft:gold_nugget", text("4. Payment Amount: " + draft.payCount, ChatFormatting.YELLOW),
						text(draft.pay == Items.AIR ? "Choose a payment item first"
								: "You have " + Stacks.countPlain(player.getInventory(), draft.pay), ChatFormatting.GRAY)),
				value -> {
					draft.payCount = value;
					paintCreate(player, menu);
				});

		menu.set(45, icon("minecraft:arrow", text("Go Back", ChatFormatting.GREEN)),
				click -> AuctionMenus.later(() -> AuctionMenus.openBrowser(player)));

		boolean ready = draft.item != Items.AIR && draft.pay != Items.AIR
				&& Stacks.countPlain(player.getInventory(), draft.pay) >= draft.payCount;
		Component summary = ready
				? text("Buy " + draft.count + " x " + Stacks.name(Stacks.id(draft.item)) + " for " + draft.payCount
						+ " x " + Stacks.name(Stacks.id(draft.pay)), ChatFormatting.GOLD)
				: text("Pick an item and enough payment first", ChatFormatting.RED);
		menu.set(49, icon(ready ? "minecraft:green_terracotta" : "minecraft:gray_terracotta",
				text("5. Confirm Buy Order", ready ? ChatFormatting.GREEN : ChatFormatting.GRAY), summary), click -> {
			if (create(player)) AuctionMenus.later(() -> AuctionMenus.openBrowser(player));
		});
		menu.fillEmpty();
	}

	private static boolean create(ServerPlayer player) {
		Draft draft = draft(player);
		if (draft.item == Items.AIR || draft.pay == Items.AIR
				|| Stacks.countPlain(player.getInventory(), draft.pay) < draft.payCount) {
			AuctionMenus.error(player, "Pick an item and make sure you have enough payment.");
			return false;
		}
		if (AuctionMenus.ordersUsed(player) >= AuctionMenus.MAX_LISTINGS) {
			AuctionMenus.error(player, "You already have " + AuctionMenus.MAX_LISTINGS + " orders.");
			return false;
		}
		ModState state = state(player);
		Stacks.removePlain(player.getInventory(), draft.pay, draft.payCount);
		state.buyOrders.add(new BuyOrder(UUID.randomUUID(), player.getUUID(), player.getName().getString(),
				Stacks.id(draft.item), draft.enchants.isEmpty() ? draft.count : 1, Map.copyOf(draft.enchants),
				Stacks.id(draft.pay), draft.payCount, System.currentTimeMillis()));
		state.setDirty();
		DRAFTS.remove(player.getUUID());
		AuctionMenus.sound(player, true);
		player.sendSystemMessage(text("Buy order created!", ChatFormatting.GREEN));
		return true;
	}

	// ------------------------------------------------------------------ enchantment chooser

	private static void openEnchants(ServerPlayer player) {
		GuiMenu.open(player, "Required Enchantments", 6, menu -> paintEnchants(player, menu));
	}

	private static void paintEnchants(ServerPlayer player, GuiMenu menu) {
		Draft draft = draft(player);
		menu.clear();
		List<Holder.Reference<Enchantment>> options = Enchants.applicable(player, draft.item);

		for (int i = 0; i < options.size() && i < 45; i++) {
			Holder.Reference<Enchantment> holder = options.get(i);
			String id = holder.key().identifier().toString();
			int level = draft.enchants.getOrDefault(id, 0);
			int max = holder.value().getMaxLevel();

			String conflict = null;
			for (String chosen : draft.enchants.keySet()) {
				Holder.Reference<Enchantment> other = Enchants.byId(player, chosen);
				if (!chosen.equals(id) && other != null && !Enchantment.areCompatible(holder, other)) {
					conflict = Enchants.name(player, chosen, draft.enchants.get(chosen));
				}
			}
			String name = Enchantment.getFullname(holder, Math.max(1, level)).getString();
			if (conflict != null) {
				menu.set(i, icon("minecraft:barrier", text(name, ChatFormatting.DARK_GRAY),
						text("Can't combine with " + conflict, ChatFormatting.RED)));
				continue;
			}
			ItemStack button = icon(level > 0 ? "minecraft:enchanted_book" : "minecraft:book",
					text(name, level > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY),
					text(level > 0 ? "Required: level " + level + " or higher" : "Not required", ChatFormatting.GRAY),
					text("Max level: " + max, ChatFormatting.DARK_GRAY),
					text("Left-click: raise   Right-click: lower", ChatFormatting.YELLOW));
			menu.set(i, button, click -> {
				int next = Math.max(0, Math.min(max, level + (click.right() ? -1 : 1)));
				if (next == 0) draft.enchants.remove(id);
				else draft.enchants.put(id, next);
				paintEnchants(player, menu);
			});
		}

		menu.set(45, icon("minecraft:barrier", text("Clear All", ChatFormatting.RED)), click -> {
			draft.enchants.clear();
			paintEnchants(player, menu);
		});
		menu.set(49, icon("minecraft:green_terracotta", text("Done", ChatFormatting.GREEN)),
				click -> AuctionMenus.later(() -> openCreate(player)));
		menu.fillEmpty();
	}

	// ------------------------------------------------------------------ viewing and filling

	/** The order as it appears in the browser and manage screens. */
	static ItemStack display(ServerPlayer player, BuyOrder order, String footer) {
		ItemStack stack = new ItemStack(Stacks.item(order.item()));
		stack.setCount(Math.max(1, Math.min(order.count(), stack.getMaxStackSize())));
		List<Component> lines = new ArrayList<>();
		lines.add(plain(text("BUY ORDER", ChatFormatting.LIGHT_PURPLE)));
		lines.add(plain(text("Wants: " + order.count() + " x " + Stacks.name(order.item()), ChatFormatting.WHITE)));
		order.enchants().forEach((id, level) ->
				lines.add(plain(text("  " + Enchants.name(player, id, level) + " or higher", ChatFormatting.AQUA))));
		lines.add(plain(text("Buyer: " + order.buyerName(), ChatFormatting.GRAY)));
		lines.add(plain(text("Pays: " + order.payCount() + " x " + Stacks.name(order.payItem()), ChatFormatting.GOLD)));
		lines.add(Component.literal(" "));
		lines.add(plain(text(footer, ChatFormatting.YELLOW)));
		stack.set(DataComponents.LORE, new ItemLore(lines));
		if (!order.enchants().isEmpty()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}

	private static BuyOrder find(ServerPlayer player, UUID orderId) {
		for (BuyOrder order : state(player).buyOrders) {
			if (order.id().equals(orderId)) return order;
		}
		return null;
	}

	/** The matching item with the fewest enchantment levels, so the seller's best gear is left alone. */
	private static int matchingSlot(ServerPlayer player, BuyOrder order) {
		int best = -1;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!Enchants.satisfies(player, stack, Stacks.item(order.item()), order.enchants())) continue;
			if (best < 0 || Enchants.totalLevels(stack) < Enchants.totalLevels(player.getInventory().getItem(best))) {
				best = i;
			}
		}
		return best;
	}

	static void openView(ServerPlayer player, UUID orderId) {
		BuyOrder order = find(player, orderId);
		if (order == null) {
			AuctionMenus.error(player, "That buy order is no longer available.");
			AuctionMenus.openBrowser(player);
			return;
		}
		boolean own = order.buyer().equals(player.getUUID());
		GuiMenu.open(player, own ? "Your Buy Order" : "Fill Buy Order", 3, menu -> {
			menu.set(13, display(player, order, own ? "Payment held in escrow" : "Sell to this buyer"));
			if (own) {
				menu.set(11, icon("minecraft:red_terracotta", text("Cancel Buy Order", ChatFormatting.RED),
						text("Your payment returns to you", ChatFormatting.GRAY)), click -> {
					cancel(player, orderId);
					AuctionMenus.later(() -> AuctionMenus.openManage(player));
				});
			} else if (order.enchants().isEmpty()) {
				int have = Stacks.countPlain(player.getInventory(), Stacks.item(order.item()));
				boolean enough = have >= order.count();
				menu.set(11, icon(enough ? "minecraft:green_terracotta" : "minecraft:gray_terracotta",
						text("Confirm Sale", enough ? ChatFormatting.GREEN : ChatFormatting.GRAY),
						text("You give: " + order.count() + " x " + Stacks.name(order.item()), ChatFormatting.GOLD),
						text("You have: " + have, enough ? ChatFormatting.GRAY : ChatFormatting.RED)), click -> {
					fillPlain(player, orderId);
					AuctionMenus.later(() -> AuctionMenus.openBrowser(player));
				});
			} else {
				int slot = matchingSlot(player, order);
				if (slot < 0) {
					menu.set(11, icon("minecraft:gray_terracotta", text("No matching item", ChatFormatting.RED),
							text("It must be undamaged, uncursed and have", ChatFormatting.GRAY),
							text("every listed enchantment", ChatFormatting.GRAY)));
				} else {
					ItemStack offered = player.getInventory().getItem(slot).copy();
					menu.set(4, offered.copy());
					menu.set(11, icon("minecraft:green_terracotta", text("Confirm Sale", ChatFormatting.GREEN),
							text("The item shown at the top will be taken", ChatFormatting.GOLD),
							text("Hover over it to check it first", ChatFormatting.GRAY)), click -> {
						fillEnchanted(player, orderId, slot, offered);
						AuctionMenus.later(() -> AuctionMenus.openBrowser(player));
					});
				}
			}
			menu.set(15, icon("minecraft:arrow", text("Go Back", ChatFormatting.GREEN)),
					click -> AuctionMenus.later(() -> AuctionMenus.openBrowser(player)));
			menu.fillEmpty();
		});
	}

	/** The order if this player may still fill it, otherwise null. */
	private static BuyOrder fillable(ServerPlayer seller, UUID orderId) {
		BuyOrder order = find(seller, orderId);
		if (order == null) {
			AuctionMenus.error(seller, "That order has already been filled or cancelled.");
			return null;
		}
		return order.buyer().equals(seller.getUUID()) ? null : order;
	}

	private static void fillPlain(ServerPlayer seller, UUID orderId) {
		BuyOrder order = fillable(seller, orderId);
		if (order == null) return;
		Item item = Stacks.item(order.item());
		if (item == Items.AIR || Stacks.countPlain(seller.getInventory(), item) < order.count()) {
			AuctionMenus.error(seller, "You don't have enough of that item (unenchanted and undamaged).");
			return;
		}
		Stacks.removePlain(seller.getInventory(), item, order.count());
		complete(seller, order, Stacks.split(item, order.count()));
	}

	private static void fillEnchanted(ServerPlayer seller, UUID orderId, int slot, ItemStack shown) {
		BuyOrder order = fillable(seller, orderId);
		if (order == null) return;
		ItemStack held = seller.getInventory().getItem(slot);
		// Only take the exact item the seller was shown.
		if (!ItemStack.isSameItemSameComponents(held, shown)
				|| !Enchants.satisfies(seller, held, Stacks.item(order.item()), order.enchants())) {
			AuctionMenus.error(seller, "That item moved or changed. Open the order again.");
			return;
		}
		ItemStack sold = held.copyWithCount(1);
		held.shrink(1);
		if (held.isEmpty()) seller.getInventory().setItem(slot, ItemStack.EMPTY);
		seller.getInventory().setChanged();
		complete(seller, order, List.of(sold));
	}

	/** Items go to the buyer's escrow and the held payment goes to the seller. */
	private static void complete(ServerPlayer seller, BuyOrder order, List<ItemStack> goods) {
		ModState state = state(seller);
		state.buyOrders.remove(order);
		for (ItemStack stack : goods) state.addToBin(order.buyer(), stack);
		for (ItemStack payment : Stacks.split(Stacks.item(order.payItem()), order.payCount())) {
			AuctionMenus.giveOrHold(seller, payment);
		}
		state.setDirty();
		AuctionMenus.sound(seller, true);
		seller.sendSystemMessage(text("Sold " + order.count() + " x " + Stacks.name(order.item()), ChatFormatting.GREEN));

		ServerPlayer buyer = seller.level().getServer().getPlayerList().getPlayer(order.buyer());
		if (buyer != null && QuestManager.wantsMessages(buyer)) {
			buyer.sendSystemMessage(text(seller.getName().getString() + " filled your order for "
					+ Stacks.name(order.item()) + ". Collect it in /ah.", ChatFormatting.GOLD));
			AuctionMenus.sound(buyer, true);
		}
	}

	private static void cancel(ServerPlayer player, UUID orderId) {
		BuyOrder order = find(player, orderId);
		if (order == null || !order.buyer().equals(player.getUUID())) {
			AuctionMenus.error(player, "That order has already been filled or removed.");
			return;
		}
		state(player).buyOrders.remove(order);
		for (ItemStack payment : Stacks.split(Stacks.item(order.payItem()), order.payCount())) {
			AuctionMenus.giveOrHold(player, payment);
		}
		state(player).setDirty();
		AuctionMenus.sound(player, true);
	}
}

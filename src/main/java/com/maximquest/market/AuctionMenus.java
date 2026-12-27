package com.maximquest.market;

import static com.maximquest.market.GuiMenu.icon;
import static com.maximquest.market.GuiMenu.plain;
import static com.maximquest.market.GuiMenu.text;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import com.maximquest.Stacks;
import com.maximquest.quest.QuestManager;
import com.maximquest.data.ModState;

/** All auction house screens and transactions. Everything here runs on the server. */
public final class AuctionMenus {
	private AuctionMenus() {
	}

	private static final int PICK_PRICE = 0;
	private static final int PICK_SEARCH = 1;
	private static final int PICK_CURRENCY = 2;
	private static final int PICK_WANTED = 3;

	/** Sell and buy orders combined, per player. */
	static final int MAX_LISTINGS = 28;
	static final int MAX_PRICE = 2304;
	private static final int PAGE_SIZE = 35;

	private enum Sort {
		NEWEST("Newest first"),
		OLDEST("Oldest first"),
		PRICE_LOW("Price: low to high"),
		PRICE_HIGH("Price: high to low"),
		NAME("Item name A-Z"),
		SELLER("Player name A-Z");

		final String label;

		Sort(String label) {
			this.label = label;
		}
	}

	private enum Category {
		WEAPONS("Weapons", "minecraft:iron_sword"),
		ARMOR("Armor", "minecraft:iron_chestplate"),
		TOOLS("Tools", "minecraft:iron_pickaxe"),
		FOOD("Food", "minecraft:apple"),
		BLOCKS("Blocks", "minecraft:grass_block"),
		MISC("Misc", "minecraft:stick");

		final String label;
		final String iconId;

		Category(String label, String iconId) {
			this.label = label;
			this.iconId = iconId;
		}

		static Category of(ItemStack stack) {
			String id = Stacks.id(stack.getItem());
			String path = id.substring(id.indexOf(':') + 1);
			if (path.endsWith("_sword") || path.endsWith("_spear") || path.equals("bow") || path.equals("crossbow")
					|| path.equals("trident") || path.equals("mace")) return WEAPONS;
			if (path.endsWith("_helmet") || path.endsWith("_chestplate") || path.endsWith("_leggings")
					|| path.endsWith("_boots") || path.equals("elytra") || path.equals("shield")) return ARMOR;
			if (path.endsWith("_pickaxe") || path.endsWith("_axe") || path.endsWith("_shovel") || path.endsWith("_hoe")
					|| path.equals("shears") || path.equals("fishing_rod") || path.equals("brush")
					|| path.equals("flint_and_steel")) return TOOLS;
			if (stack.has(DataComponents.FOOD)) return FOOD;
			if (stack.getItem() instanceof BlockItem) return BLOCKS;
			return MISC;
		}
	}

	/** A half-finished listing. The item stays in the inventory until the player confirms. */
	private static final class Draft {
		int slot = -1;
		ItemStack offer = ItemStack.EMPTY;
		Item price = Items.AIR;
		int count = 1;
	}

	/** Per-player menu settings; not saved. */
	private static final class Session {
		Sort sort = Sort.NEWEST;
		Category category;
		String search = "";
		String currency = "";
		int page;
		boolean buying;
		Draft draft = new Draft();
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static final Queue<Runnable> QUEUE = new ArrayDeque<>();

	private static Session session(ServerPlayer player) {
		return SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
	}

	public static void forget(UUID playerId) {
		SESSIONS.remove(playerId);
		BuyOrderMenus.forget(playerId);
	}

	/** Screens are switched on the next tick so we never replace a menu while it is handling a click. */
	public static void runQueued() {
		int pending = QUEUE.size();
		for (int i = 0; i < pending; i++) QUEUE.remove().run();
	}

	public static void later(Runnable task) {
		QUEUE.add(task);
	}

	private static ModState state(ServerPlayer player) {
		return ModState.get(player.level().getServer());
	}

	static void sound(ServerPlayer player, boolean success) {
		player.level().playSound(null, player.blockPosition(),
				success ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 1f);
	}

	static void error(ServerPlayer player, String message) {
		player.sendSystemMessage(text(message, ChatFormatting.RED));
		sound(player, false);
	}

	// ------------------------------------------------------------------ browser

	public static void openBrowser(ServerPlayer player) {
		String title = session(player).buying ? "Buy Orders" : "Auctions Browser";
		GuiMenu.open(player, title, 6, menu -> paintBrowser(player, menu));
	}

	/** What the browser needs to filter and sort, whether it is a sell or a buy order. */
	private record Card(ItemStack subject, String priceItem, double unitPrice, String playerName, long created,
			boolean own, ItemStack icon, Runnable open) {
	}

	private static List<Card> cards(ServerPlayer player) {
		Session session = session(player);
		if (session.buying) {
			return state(player).buyOrders.stream().map(o -> {
				boolean own = o.buyer().equals(player.getUUID());
				return new Card(new ItemStack(Stacks.item(o.item())), o.payItem(), (double) o.payCount() / o.count(),
						o.buyerName(), o.created(), own,
						BuyOrderMenus.display(player, o, own ? "Your order. Click to manage" : "Click to sell"),
						() -> BuyOrderMenus.openView(player, o.id()));
			}).toList();
		}
		return state(player).listings.stream().map(l -> {
			boolean own = l.seller().equals(player.getUUID());
			return new Card(l.offer(), l.priceItem(), (double) l.priceCount() / l.offer().getCount(), l.sellerName(),
					l.created(), own, display(l, own ? "Your listing. Click to manage" : "Click to view"),
					() -> openView(player, l.id()));
		}).toList();
	}

	private static List<Card> visibleCards(ServerPlayer player) {
		Session session = session(player);
		Comparator<Card> byTime = Comparator.comparingLong(Card::created);
		Comparator<Card> byCurrency = Comparator.comparing(c -> Stacks.name(c.priceItem()));
		Comparator<Card> unitPrice = Comparator.comparingDouble(Card::unitPrice);
		Comparator<Card> order = switch (session.sort) {
			case NEWEST -> byTime.reversed();
			case OLDEST -> byTime;
			case PRICE_LOW -> byCurrency.thenComparing(unitPrice);
			case PRICE_HIGH -> byCurrency.thenComparing(unitPrice.reversed());
			case NAME -> Comparator.comparing((Card c) -> c.subject().getHoverName().getString().toLowerCase(Locale.ROOT));
			case SELLER -> Comparator.comparing((Card c) -> c.playerName().toLowerCase(Locale.ROOT));
		};
		return cards(player).stream()
				.filter(c -> session.category == null || Category.of(c.subject()) == session.category)
				.filter(c -> session.search.isEmpty() || Stacks.id(c.subject().getItem()).equals(session.search))
				.filter(c -> session.currency.isEmpty() || c.priceItem().equals(session.currency))
				.sorted(order)
				.toList();
	}

	/** A copy of the offered stack with seller and price added to its tooltip. */
	private static ItemStack display(Listing listing, String footer) {
		ItemStack stack = listing.offer().copy();
		ItemLore old = stack.get(DataComponents.LORE);
		List<Component> lines = new ArrayList<>(old == null ? List.of() : old.lines());
		lines.add(Component.literal(" "));
		lines.add(plain(text("Seller: " + listing.sellerName(), ChatFormatting.GRAY)));
		lines.add(plain(text("Price: " + listing.priceCount() + " x " + Stacks.name(listing.priceItem()), ChatFormatting.GOLD)));
		lines.add(Component.literal(" "));
		lines.add(plain(text(footer, ChatFormatting.YELLOW)));
		stack.set(DataComponents.LORE, new ItemLore(lines));
		return stack;
	}

	private static void paintBrowser(ServerPlayer player, GuiMenu menu) {
		Session session = session(player);
		List<Card> listings = visibleCards(player);
		int pages = Math.max(1, (listings.size() + PAGE_SIZE - 1) / PAGE_SIZE);
		session.page = Math.max(0, Math.min(session.page, pages - 1));
		Runnable repaint = () -> paintBrowser(player, menu);
		menu.clear();

		for (Category category : Category.values()) {
			boolean selected = session.category == category;
			ItemStack stack = icon(category.iconId,
					text((selected ? "▶ " : "") + category.label, selected ? ChatFormatting.GREEN : ChatFormatting.GOLD),
					text(selected ? "Click to show everything" : "Click to filter", ChatFormatting.GRAY));
			if (selected) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			menu.set(category.ordinal() * 9, stack, click -> {
				session.category = selected ? null : category;
				session.page = 0;
				repaint.run();
			});
		}

		for (int i = 0; i < PAGE_SIZE; i++) {
			int slot = (i / 7) * 9 + 2 + (i % 7);
			int index = session.page * PAGE_SIZE + i;
			if (index >= listings.size()) continue;
			Card card = listings.get(index);
			menu.set(slot, card.icon(), click -> later(card.open()));
		}
		// Fill the frame first, then leave unused listing slots truly empty.
		menu.fillEmpty();
		for (int i = listings.size() - session.page * PAGE_SIZE; i < PAGE_SIZE; i++) {
			if (i >= 0) menu.set((i / 7) * 9 + 2 + (i % 7), ItemStack.EMPTY);
		}

		menu.set(46, icon(session.buying ? "minecraft:writable_book" : "minecraft:emerald",
				text(session.buying ? "Viewing: Buy Orders" : "Viewing: Sell Orders", ChatFormatting.LIGHT_PURPLE),
				text("Click to view " + (session.buying ? "sell orders" : "buy orders"), ChatFormatting.YELLOW)), click -> {
			session.buying = !session.buying;
			session.page = 0;
			later(() -> openBrowser(player));
		});

		if (session.page > 0) {
			menu.set(47, icon("minecraft:arrow", text("Previous Page", ChatFormatting.GREEN)), click -> {
				session.page--;
				repaint.run();
			});
		}
		if (session.page < pages - 1) {
			menu.set(53, icon("minecraft:arrow", text("Next Page (" + (session.page + 2) + "/" + pages + ")", ChatFormatting.GREEN)), click -> {
				session.page++;
				repaint.run();
			});
		}

		menu.set(48, icon("minecraft:oak_sign", text("Search", ChatFormatting.GREEN),
				text("Item: " + (session.search.isEmpty() ? "any" : Stacks.name(session.search)), ChatFormatting.GRAY),
				text("Asking for: " + (session.currency.isEmpty() ? "anything" : Stacks.name(session.currency)), ChatFormatting.GRAY),
				text("Left-click: search for an item", ChatFormatting.YELLOW),
				text("Right-click: filter by price item", ChatFormatting.YELLOW),
				text("Shift-click: clear filters", ChatFormatting.YELLOW)), click -> {
			if (click.shift()) {
				session.search = "";
				session.currency = "";
				session.page = 0;
				repaint.run();
			} else {
				pickItem(player, click.right() ? PICK_CURRENCY : PICK_SEARCH);
			}
		});

		menu.set(49, icon("minecraft:golden_horse_armor", text("Create Order", ChatFormatting.GREEN),
				text("Sell an item, or ask to buy one", ChatFormatting.GRAY)), click -> later(() -> openCreateChoice(player)));

		menu.set(50, icon("minecraft:book", text("Manage Orders", ChatFormatting.GREEN),
				text("View or cancel your orders", ChatFormatting.GRAY)), click -> later(() -> openManage(player)));

		menu.set(51, claimIcon(player), click -> {
			claim(player);
			repaint.run();
		});

		List<Component> sortLines = new ArrayList<>();
		for (Sort sort : Sort.values()) {
			sortLines.add(text((sort == session.sort ? "▶ " : "  ") + sort.label,
					sort == session.sort ? ChatFormatting.AQUA : ChatFormatting.GRAY));
		}
		sortLines.add(text("Price sorts group by price item, then cost per unit", ChatFormatting.DARK_GRAY));
		sortLines.add(text("Left/right-click to switch", ChatFormatting.YELLOW));
		menu.set(52, icon("minecraft:hopper", text("Sort", ChatFormatting.GREEN), sortLines.toArray(Component[]::new)), click -> {
			int count = Sort.values().length;
			session.sort = Sort.values()[(session.sort.ordinal() + (click.right() ? count - 1 : 1)) % count];
			session.page = 0;
			repaint.run();
		});
	}

	// ------------------------------------------------------------------ buying and cancelling

	private static Listing find(ServerPlayer player, UUID listingId) {
		for (Listing listing : state(player).listings) {
			if (listing.id().equals(listingId)) return listing;
		}
		return null;
	}

	private static void openView(ServerPlayer player, UUID listingId) {
		Listing listing = find(player, listingId);
		if (listing == null) {
			error(player, "That listing is no longer available.");
			openBrowser(player);
			return;
		}
		boolean own = listing.seller().equals(player.getUUID());
		GuiMenu.open(player, own ? "Your Listing" : "Confirm Purchase", 3, menu -> {
			menu.set(13, display(listing, own ? "Held in escrow" : "You are buying this"));
			if (own) {
				menu.set(11, icon("minecraft:red_terracotta", text("Cancel Listing", ChatFormatting.RED),
						text("The item returns to you", ChatFormatting.GRAY)), click -> {
					cancel(player, listingId);
					later(() -> openManage(player));
				});
			} else {
				int have = Stacks.countPlain(player.getInventory(), Stacks.item(listing.priceItem()));
				boolean enough = have >= listing.priceCount();
				menu.set(11, icon(enough ? "minecraft:green_terracotta" : "minecraft:gray_terracotta",
						text("Confirm Purchase", enough ? ChatFormatting.GREEN : ChatFormatting.GRAY),
						text("Cost: " + listing.priceCount() + " x " + Stacks.name(listing.priceItem()), ChatFormatting.GOLD),
						text("You have: " + have, enough ? ChatFormatting.GRAY : ChatFormatting.RED)), click -> {
					buy(player, listingId);
					later(() -> openBrowser(player));
				});
			}
			menu.set(15, icon("minecraft:arrow", text("Go Back", ChatFormatting.GREEN)),
					click -> later(() -> openBrowser(player)));
			menu.fillEmpty();
		});
	}

	private static void buy(ServerPlayer buyer, UUID listingId) {
		Listing listing = find(buyer, listingId);
		if (listing == null) {
			error(buyer, "Someone else got there first.");
			return;
		}
		if (listing.seller().equals(buyer.getUUID())) return;
		Item price = Stacks.item(listing.priceItem());
		if (price == Items.AIR || Stacks.countPlain(buyer.getInventory(), price) < listing.priceCount()) {
			error(buyer, "You can't afford this. Payment items must be unenchanted and undamaged.");
			return;
		}

		ModState state = state(buyer);
		state.listings.remove(listing);
		Stacks.removePlain(buyer.getInventory(), price, listing.priceCount());
		for (ItemStack payment : Stacks.split(price, listing.priceCount())) {
			state.addToBin(listing.seller(), payment);
		}
		giveOrHold(buyer, listing.offer());
		state.setDirty();
		sound(buyer, true);
		buyer.sendSystemMessage(text("Purchased " + listing.offer().getCount() + " x "
				+ listing.offer().getHoverName().getString(), ChatFormatting.GREEN));

		ServerPlayer seller = buyer.level().getServer().getPlayerList().getPlayer(listing.seller());
		if (seller != null && QuestManager.wantsMessages(seller)) {
			seller.sendSystemMessage(text(buyer.getName().getString() + " bought your "
					+ listing.offer().getHoverName().getString() + ". Collect your earnings in /ah.", ChatFormatting.GOLD));
			sound(seller, true);
		}
	}

	static void giveOrHold(ServerPlayer player, ItemStack stack) {
		ItemStack rest = Stacks.insert(player.getInventory(), stack);
		if (!rest.isEmpty()) {
			state(player).addToBin(player.getUUID(), rest);
			player.sendSystemMessage(text("Inventory full: the item is waiting under Claim.", ChatFormatting.YELLOW));
		}
	}

	private static void cancel(ServerPlayer player, UUID listingId) {
		Listing listing = find(player, listingId);
		if (listing == null || !listing.seller().equals(player.getUUID())) {
			error(player, "That listing has already sold or been removed.");
			return;
		}
		state(player).listings.remove(listing);
		giveOrHold(player, listing.offer());
		state(player).setDirty();
		sound(player, true);
	}

	// ------------------------------------------------------------------ escrow

	private static ItemStack claimIcon(ServerPlayer player) {
		List<ItemStack> bin = state(player).bin(player.getUUID());
		List<Component> lines = new ArrayList<>();
		if (bin.isEmpty()) {
			lines.add(text("Nothing to collect", ChatFormatting.GRAY));
		} else {
			for (int i = 0; i < Math.min(10, bin.size()); i++) {
				lines.add(text(bin.get(i).getCount() + " x " + bin.get(i).getHoverName().getString(), ChatFormatting.GOLD));
			}
			if (bin.size() > 10) lines.add(text("...and " + (bin.size() - 10) + " more stacks", ChatFormatting.GRAY));
			lines.add(text("Click to collect", ChatFormatting.YELLOW));
		}
		ItemStack stack = icon("minecraft:cauldron", text("Claim Items & Earnings", ChatFormatting.GREEN), lines.toArray(Component[]::new));
		if (!bin.isEmpty()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}

	private static void claim(ServerPlayer player) {
		ModState state = state(player);
		List<ItemStack> bin = state.bin(player.getUUID());
		if (bin.isEmpty()) return;
		List<ItemStack> left = new ArrayList<>();
		for (ItemStack stack : bin) {
			ItemStack rest = Stacks.insert(player.getInventory(), stack);
			if (!rest.isEmpty()) left.add(rest);
		}
		bin.clear();
		bin.addAll(left);
		state.setDirty();
		sound(player, true);
		if (!left.isEmpty()) {
			player.sendSystemMessage(text("Your inventory is full; the rest is still in escrow.", ChatFormatting.YELLOW));
		}
	}

	// ------------------------------------------------------------------ managing

	static void openManage(ServerPlayer player) {
		GuiMenu.open(player, "Manage Orders", 6, menu -> paintManage(player, menu));
	}

	private static void paintManage(ServerPlayer player, GuiMenu menu) {
		menu.clear();
		int used = 0;
		for (Listing listing : state(player).listings) {
			if (!listing.seller().equals(player.getUUID()) || used >= 45) continue;
			menu.set(used++, display(listing, "Click to cancel"), click -> later(() -> openView(player, listing.id())));
		}
		for (BuyOrder order : state(player).buyOrders) {
			if (!order.buyer().equals(player.getUUID()) || used >= 45) continue;
			menu.set(used++, BuyOrderMenus.display(player, order, "Click to cancel"),
					click -> later(() -> BuyOrderMenus.openView(player, order.id())));
		}
		for (int slot = 45; slot < 54; slot++) {
			menu.set(slot, icon("minecraft:black_stained_glass_pane", Component.literal(" ")));
		}
		menu.set(45, icon("minecraft:arrow", text("Go Back", ChatFormatting.GREEN)), click -> later(() -> openBrowser(player)));
		menu.set(49, icon("minecraft:golden_horse_armor", text("Create Order", ChatFormatting.GREEN),
				text(ordersUsed(player) + "/" + MAX_LISTINGS + " orders used", ChatFormatting.GRAY)),
				click -> later(() -> openCreateChoice(player)));
		menu.set(51, claimIcon(player), click -> {
			claim(player);
			paintManage(player, menu);
		});
	}

	// ------------------------------------------------------------------ creating

	static long ordersUsed(ServerPlayer player) {
		UUID id = player.getUUID();
		return state(player).listings.stream().filter(l -> l.seller().equals(id)).count()
				+ state(player).buyOrders.stream().filter(o -> o.buyer().equals(id)).count();
	}

	private static void openCreateChoice(ServerPlayer player) {
		GuiMenu.open(player, "Create Order", 3, menu -> {
			menu.set(11, icon("minecraft:emerald", text("Sell Order", ChatFormatting.GREEN),
					text("Offer an item and name your price", ChatFormatting.GRAY)), click -> later(() -> openCreate(player)));
			menu.set(15, icon("minecraft:writable_book", text("Buy Order", ChatFormatting.LIGHT_PURPLE),
					text("Ask for an item and put up the payment", ChatFormatting.GRAY)),
					click -> later(() -> BuyOrderMenus.openCreate(player)));
			menu.set(22, icon("minecraft:arrow", text("Go Back", ChatFormatting.GREEN)),
					click -> later(() -> openBrowser(player)));
			menu.fillEmpty();
		});
	}

	private static void openCreate(ServerPlayer player) {
		GuiMenu.open(player, "Create Listing", 6, menu -> {
			paintCreate(player, menu);
			menu.onInventoryClick((slot, click) -> {
				choose(player, slot, click.right());
				paintCreate(player, menu);
			});
		});
	}

	/** Left-click offers the whole stack; right-click adds one at a time. */
	private static void choose(ServerPlayer player, int slot, boolean one) {
		if (slot < 0 || slot >= Inventory.INVENTORY_SIZE) return;
		Draft draft = session(player).draft;
		ItemStack stack = player.getInventory().getItem(slot);
		if (stack.isEmpty()) return;
		int count = stack.getCount();
		if (one) {
			boolean same = draft.slot == slot && ItemStack.isSameItemSameComponents(draft.offer, stack);
			count = same ? Math.min(stack.getCount(), draft.offer.getCount() + 1) : 1;
		}
		draft.slot = slot;
		draft.offer = stack.copyWithCount(count);
	}

	private static boolean stillHolding(ServerPlayer player, Draft draft) {
		if (draft.slot < 0 || draft.offer.isEmpty()) return false;
		ItemStack held = player.getInventory().getItem(draft.slot);
		return ItemStack.isSameItemSameComponents(held, draft.offer) && held.getCount() >= draft.offer.getCount();
	}

	private static void paintCreate(ServerPlayer player, GuiMenu menu) {
		Draft draft = session(player).draft;
		if (!stillHolding(player, draft)) {
			draft.slot = -1;
			draft.offer = ItemStack.EMPTY;
		}
		menu.clear();

		menu.set(11, icon("minecraft:oak_sign", text("1. Item You're Offering", ChatFormatting.YELLOW),
				text("Put it in the slot below", ChatFormatting.GRAY)));
		if (draft.offer.isEmpty()) {
			menu.set(20, icon("minecraft:light_gray_stained_glass_pane", text("Offer Slot (empty)", ChatFormatting.GRAY),
					text("Click an item in your inventory", ChatFormatting.YELLOW),
					text("Left-click: whole stack", ChatFormatting.GRAY),
					text("Right-click: one at a time", ChatFormatting.GRAY)));
		} else {
			menu.set(20, draft.offer.copy(), click -> {
				draft.slot = -1;
				draft.offer = ItemStack.EMPTY;
				paintCreate(player, menu);
			});
		}

		menu.set(15, icon("minecraft:oak_sign", text("2. Item You Want", ChatFormatting.YELLOW),
				text("Click the slot below to choose", ChatFormatting.GRAY)));
		ItemStack wanted = draft.price == Items.AIR
				? icon("minecraft:light_gray_stained_glass_pane", text("Request Slot (empty)", ChatFormatting.GRAY),
						text("Click to pick an item", ChatFormatting.YELLOW))
				: icon(Stacks.id(draft.price), text(Stacks.name(Stacks.id(draft.price)), ChatFormatting.WHITE),
						text("Click to change", ChatFormatting.YELLOW));
		menu.set(24, wanted, click -> pickItem(player, PICK_PRICE));

		int[] steps = {-64, -10, -1, 0, 1, 10, 64};
		for (int i = 0; i < steps.length; i++) {
			int step = steps[i];
			if (step == 0) {
				ItemStack display = icon("minecraft:paper", text("3. Quantity Wanted: " + draft.count, ChatFormatting.YELLOW),
						text("Use the buttons on either side", ChatFormatting.GRAY));
				display.setCount(Math.max(1, Math.min(draft.count, display.getMaxStackSize())));
				menu.set(31, display);
				continue;
			}
			String pane = step > 0 ? "minecraft:lime_stained_glass_pane" : "minecraft:red_stained_glass_pane";
			menu.set(28 + i, icon(pane, text((step > 0 ? "+" : "") + step, step > 0 ? ChatFormatting.GREEN : ChatFormatting.RED)),
					click -> {
						draft.count = Math.max(1, Math.min(MAX_PRICE, draft.count + step));
						paintCreate(player, menu);
					});
		}

		menu.set(45, icon("minecraft:arrow", text("Go Back", ChatFormatting.GREEN)), click -> later(() -> openBrowser(player)));

		boolean ready = !draft.offer.isEmpty() && draft.price != Items.AIR;
		Component summary = ready
				? text(draft.offer.getCount() + " x " + draft.offer.getHoverName().getString() + " for " + draft.count
						+ " x " + Stacks.name(Stacks.id(draft.price)), ChatFormatting.GOLD)
				: text("Complete steps 1 and 2 first", ChatFormatting.RED);
		menu.set(49, icon(ready ? "minecraft:green_terracotta" : "minecraft:gray_terracotta",
				text("4. Confirm Listing", ready ? ChatFormatting.GREEN : ChatFormatting.GRAY), summary), click -> {
			if (create(player)) later(() -> openBrowser(player));
		});
		menu.fillEmpty();
	}

	private static boolean create(ServerPlayer player) {
		Draft draft = session(player).draft;
		if (draft.price == Items.AIR || !stillHolding(player, draft)) {
			error(player, "Choose both an item to sell and an item you want.");
			return false;
		}
		ModState state = state(player);
		if (ordersUsed(player) >= MAX_LISTINGS) {
			error(player, "You already have " + MAX_LISTINGS + " orders.");
			return false;
		}

		Inventory inventory = player.getInventory();
		ItemStack held = inventory.getItem(draft.slot);
		ItemStack escrow = held.copyWithCount(draft.offer.getCount());
		held.shrink(escrow.getCount());
		if (held.isEmpty()) inventory.setItem(draft.slot, ItemStack.EMPTY);
		inventory.setChanged();

		state.listings.add(new Listing(UUID.randomUUID(), player.getUUID(), player.getName().getString(), escrow,
				Stacks.id(draft.price), draft.count, System.currentTimeMillis()));
		state.setDirty();
		session(player).draft = new Draft();
		sound(player, true);
		player.sendSystemMessage(text("Listing created!", ChatFormatting.GREEN));
		return true;
	}

	// ------------------------------------------------------------------ item picker

	private static void pickItem(ServerPlayer player, int purpose) {
		later(() -> ItemPicker.open(player, purpose, ""));
	}

	static void pickWanted(ServerPlayer player) {
		pickItem(player, PICK_WANTED);
	}

	static void onItemPicked(ServerPlayer player, int purpose, Item item) {
		Session session = session(player);
		if (item != Items.AIR) {
			switch (purpose) {
				case PICK_PRICE -> session.draft.price = item;
				case PICK_SEARCH -> session.search = Stacks.id(item);
				case PICK_CURRENCY -> session.currency = Stacks.id(item);
				case PICK_WANTED -> BuyOrderMenus.setWanted(player, item);
				default -> {
				}
			}
			session.page = 0;
		}
		if (purpose == PICK_PRICE) openCreate(player);
		else if (purpose == PICK_WANTED) BuyOrderMenus.openCreate(player);
		else openBrowser(player);
	}
}

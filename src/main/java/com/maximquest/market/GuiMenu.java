package com.maximquest.market;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;

import com.maximquest.Stacks;

/**
 * A vanilla chest screen used as a button menu. Nothing can ever be moved in or out of it:
 * every click is intercepted on the server.
 */
public final class GuiMenu extends ChestMenu {
	public record Click(boolean right, boolean shift) {
	}

	private final SimpleContainer icons;
	private final int size;
	private final List<Consumer<Click>> actions = new ArrayList<>();
	/** Called when the player clicks a stack in their own inventory. */
	private InventoryClick inventoryClick;
	/** Set on menus that should repaint while open. */
	public Runnable refresh;

	public interface InventoryClick {
		void click(int inventorySlot, Click click);
	}

	public GuiMenu(int containerId, Inventory inventory, int rows) {
		this(containerId, inventory, rows, new SimpleContainer(rows * 9));
	}

	private GuiMenu(int containerId, Inventory inventory, int rows, SimpleContainer icons) {
		super(typeFor(rows), containerId, inventory, icons, rows);
		this.icons = icons;
		this.size = rows * 9;
		for (int i = 0; i < size; i++) actions.add(null);
	}

	private static MenuType<?> typeFor(int rows) {
		return rows == 3 ? MenuType.GENERIC_9x3 : MenuType.GENERIC_9x6;
	}

	public static void open(ServerPlayer player, String title, int rows, Consumer<GuiMenu> painter) {
		player.openMenu(new MenuProvider() {
			@Override
			public Component getDisplayName() {
				return Component.literal(title);
			}

			@Override
			public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player p) {
				GuiMenu menu = new GuiMenu(containerId, inventory, rows);
				painter.accept(menu);
				return menu;
			}

			// Fabric API hook: keeps the mouse where it is when switching screens.
			public boolean shouldCloseCurrentScreen() {
				return false;
			}
		});
	}

	public boolean isEmpty(int slot) {
		return icons.getItem(slot).isEmpty();
	}

	public void clear() {
		for (int i = 0; i < size; i++) {
			icons.setItem(i, ItemStack.EMPTY);
			actions.set(i, null);
		}
	}

	public void set(int slot, ItemStack stack) {
		set(slot, stack, null);
	}

	public void set(int slot, ItemStack stack, Consumer<Click> action) {
		icons.setItem(slot, stack);
		actions.set(slot, action);
	}

	public void fillEmpty() {
		ItemStack pane = icon("minecraft:black_stained_glass_pane", Component.literal(" "));
		pane.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, TooltipDisplay.DEFAULT.hiddenComponents()));
		for (int i = 0; i < size; i++) {
			if (icons.getItem(i).isEmpty()) icons.setItem(i, pane.copy());
		}
	}

	public void onInventoryClick(InventoryClick handler) {
		this.inventoryClick = handler;
	}

	/** Builds a named button icon with tooltip lines. */
	public static ItemStack icon(String itemId, Component name, Component... lore) {
		ItemStack stack = new ItemStack(Stacks.item(itemId));
		stack.set(DataComponents.CUSTOM_NAME, plain(name));
		List<Component> lines = new ArrayList<>();
		for (Component line : lore) lines.add(plain(line));
		if (!lines.isEmpty()) stack.set(DataComponents.LORE, new ItemLore(lines));
		stack.set(DataComponents.TOOLTIP_DISPLAY,
				TooltipDisplay.DEFAULT.withHidden(DataComponents.ATTRIBUTE_MODIFIERS, true));
		return stack;
	}

	/** Custom names and lore are italic by default; turn that off. */
	public static Component plain(Component text) {
		return text.copy().withStyle(style -> style.withItalic(false));
	}

	public static Component text(String text, ChatFormatting color) {
		return Component.literal(text).withStyle(color);
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput input, Player player) {
		boolean normal = input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE;
		if (normal && slotId >= 0 && slotId < this.slots.size()) {
			Click click = new Click(button == AbstractContainerMenu.CONTAINER_CLICK_SECONDARY, input == ContainerInput.QUICK_MOVE);
			if (slotId < size) {
				Consumer<Click> action = actions.get(slotId);
				if (action != null) action.accept(click);
			} else if (inventoryClick != null) {
				Slot slot = this.slots.get(slotId);
				if (slot.hasItem()) inventoryClick.click(slot.getContainerSlot(), click);
			}
		}
		// The client guesses that items moved; overwrite its guess with the truth.
		sendAllDataToRemote();
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		return ItemStack.EMPTY;
	}
}

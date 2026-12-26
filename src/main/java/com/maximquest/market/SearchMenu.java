package com.maximquest.market;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetDataPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A vanilla anvil screen used only as a text box. Nothing can be taken out of it. */
final class SearchMenu extends AnvilMenu {
	private static final int INPUT = 0;
	private static final int RESULT = 2;

	private final ServerPlayer owner;
	private final Consumer<String> done;
	private String query = "";

	SearchMenu(int containerId, Inventory inventory, ServerPlayer owner, Consumer<String> done) {
		super(containerId, inventory);
		this.owner = owner;
		this.done = done;

		// An empty custom name leaves the client's text box blank.
		ItemStack paper = new ItemStack(Items.PAPER);
		paper.set(DataComponents.ITEM_NAME, Component.empty());
		paper.set(DataComponents.CUSTOM_NAME, Component.literal(""));
		getSlot(INPUT).set(paper);
		showResult();
	}

	private void showResult() {
		getSlot(RESULT).set(GuiMenu.icon("minecraft:lime_dye",
				GuiMenu.text(query.isEmpty() ? "Show all items" : "Search: " + query, ChatFormatting.GREEN)));
	}

	@Override
	public boolean setItemName(String name) {
		query = name.trim();
		showResult();
		// The client draws its own anvil result and cost, so overwrite both.
		owner.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), RESULT,
				getSlot(RESULT).getItem().copy()));
		owner.connection.send(new ClientboundContainerSetDataPacket(containerId, 0, 0));
		return true;
	}

	@Override
	public void createResult() {
		// The result slot is only ever our button.
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput input, Player player) {
		if (slotId == RESULT && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)) {
			done.accept(query);
		}
		sendAllDataToRemote();
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	@Override
	public void removed(Player player) {
		// Clear first so the menu's items are never handed to the player.
		getSlot(INPUT).set(ItemStack.EMPTY);
		getSlot(RESULT).set(ItemStack.EMPTY);
		super.removed(player);
	}
}

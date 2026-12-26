package com.maximquest;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Small item and inventory helpers. */
public final class Stacks {
	private Stacks() {
	}

	/** Looks an item up by id, returning air if it does not exist. */
	public static Item item(String id) {
		Identifier identifier = Identifier.tryParse(id);
		if (identifier == null) return Items.AIR;
		return BuiltInRegistries.ITEM.getOptional(identifier).orElse(Items.AIR);
	}

	public static String id(Item item) {
		return BuiltInRegistries.ITEM.getKey(item).toString();
	}

	public static String name(String itemId) {
		return new ItemStack(item(itemId)).getHoverName().getString();
	}

	/** "Plain" means no enchantments, damage, custom name and so on, so gear you care about is never taken. */
	private static boolean isPlain(ItemStack stack, Item item) {
		return !stack.isEmpty() && stack.is(item) && stack.getComponentsPatch().isEmpty();
	}

	public static int countPlain(Inventory inventory, Item item) {
		int total = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			if (isPlain(stack, item)) total += stack.getCount();
		}
		return total;
	}

	/** Call countPlain first to make sure there is enough. */
	public static void removePlain(Inventory inventory, Item item, int amount) {
		for (int i = 0; i < Inventory.INVENTORY_SIZE && amount > 0; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!isPlain(stack, item)) continue;
			int taken = Math.min(amount, stack.getCount());
			stack.shrink(taken);
			amount -= taken;
			if (stack.isEmpty()) inventory.setItem(i, ItemStack.EMPTY);
		}
		inventory.setChanged();
	}

	public static List<ItemStack> split(Item item, int count) {
		List<ItemStack> result = new ArrayList<>();
		int max = new ItemStack(item).getMaxStackSize();
		while (count > 0) {
			int size = Math.min(count, max);
			result.add(new ItemStack(item, size));
			count -= size;
		}
		return result;
	}

	/**
	 * Puts as much of the stack as fits into the main inventory and returns the rest.
	 * Unlike Inventory#add this never deletes overflow for creative players.
	 */
	public static ItemStack insert(Inventory inventory, ItemStack input) {
		ItemStack stack = input.copy();
		for (int i = 0; i < Inventory.INVENTORY_SIZE && !stack.isEmpty(); i++) {
			ItemStack existing = inventory.getItem(i);
			if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, stack)) continue;
			int moved = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
			if (moved > 0) {
				existing.grow(moved);
				stack.shrink(moved);
			}
		}
		for (int i = 0; i < Inventory.INVENTORY_SIZE && !stack.isEmpty(); i++) {
			if (!inventory.getItem(i).isEmpty()) continue;
			inventory.setItem(i, stack.copy());
			stack.setCount(0);
		}
		inventory.setChanged();
		return stack;
	}
}

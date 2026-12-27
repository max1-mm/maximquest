package com.maximquest.market;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Enchantment lookups for buy orders. */
final class Enchants {
	private Enchants() {
	}

	private static List<Holder.Reference<Enchantment>> all(ServerPlayer player) {
		return player.level().getServer().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
				.sorted(Comparator.comparing((Holder.Reference<Enchantment> h) -> h.key().identifier().toString()))
				.toList();
	}

	/** Every enchantment (except curses) that can go on the item. Empty for things that can't be enchanted. */
	static List<Holder.Reference<Enchantment>> applicable(ServerPlayer player, Item item) {
		ItemStack stack = new ItemStack(item);
		return all(player).stream()
				.filter(h -> h.value().canEnchant(stack) && !h.is(EnchantmentTags.CURSE))
				.toList();
	}

	static Holder.Reference<Enchantment> byId(ServerPlayer player, String id) {
		for (Holder.Reference<Enchantment> holder : all(player)) {
			if (holder.key().identifier().toString().equals(id)) return holder;
		}
		return null;
	}

	static String name(ServerPlayer player, String id, int level) {
		Holder.Reference<Enchantment> holder = byId(player, id);
		return holder == null ? id : Enchantment.getFullname(holder, level).getString();
	}

	private static ItemEnchantments on(ItemStack stack) {
		return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
	}

	/** Undamaged, uncursed and carrying at least every requested enchantment. */
	static boolean satisfies(ServerPlayer player, ItemStack stack, Item item, Map<String, Integer> wanted) {
		if (stack.isEmpty() || !stack.is(item) || stack.isDamaged()) return false;
		ItemEnchantments enchantments = on(stack);
		for (Holder<Enchantment> holder : enchantments.keySet()) {
			if (holder.is(EnchantmentTags.CURSE)) return false;
		}
		for (Map.Entry<String, Integer> entry : wanted.entrySet()) {
			Holder.Reference<Enchantment> holder = byId(player, entry.getKey());
			if (holder == null || enchantments.getLevel(holder) < entry.getValue()) return false;
		}
		return true;
	}

	static int totalLevels(ItemStack stack) {
		ItemEnchantments enchantments = on(stack);
		int total = 0;
		for (Holder<Enchantment> holder : enchantments.keySet()) total += enchantments.getLevel(holder);
		return total;
	}
}

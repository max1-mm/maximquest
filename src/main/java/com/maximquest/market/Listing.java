package com.maximquest.market;

import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

/** An active listing. The offered stack lives here (in escrow) until bought or cancelled. */
public record Listing(UUID id, UUID seller, String sellerName, ItemStack offer, String priceItem, int priceCount, long created) {
	public static final Codec<Listing> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Listing::id),
			UUIDUtil.STRING_CODEC.fieldOf("seller").forGetter(Listing::seller),
			Codec.STRING.fieldOf("seller_name").forGetter(Listing::sellerName),
			ItemStack.CODEC.fieldOf("offer").forGetter(Listing::offer),
			Codec.STRING.fieldOf("price_item").forGetter(Listing::priceItem),
			Codec.INT.fieldOf("price_count").forGetter(Listing::priceCount),
			Codec.LONG.fieldOf("created").forGetter(Listing::created)
	).apply(instance, Listing::new));
}

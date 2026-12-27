package com.maximquest.market;

import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;

/**
 * A request to buy items. The payment has already been taken from the buyer and is held
 * in escrow until someone fills the order or the buyer cancels it.
 */
public record BuyOrder(UUID id, UUID buyer, String buyerName, String item, int count, Map<String, Integer> enchants,
		String payItem, int payCount, long created) {
	public static final Codec<BuyOrder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(BuyOrder::id),
			UUIDUtil.STRING_CODEC.fieldOf("buyer").forGetter(BuyOrder::buyer),
			Codec.STRING.fieldOf("buyer_name").forGetter(BuyOrder::buyerName),
			Codec.STRING.fieldOf("item").forGetter(BuyOrder::item),
			Codec.INT.fieldOf("count").forGetter(BuyOrder::count),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("enchants", Map.of()).forGetter(BuyOrder::enchants),
			Codec.STRING.fieldOf("pay_item").forGetter(BuyOrder::payItem),
			Codec.INT.fieldOf("pay_count").forGetter(BuyOrder::payCount),
			Codec.LONG.fieldOf("created").forGetter(BuyOrder::created)
	).apply(instance, BuyOrder::new));
}

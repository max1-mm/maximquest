package com.maximquest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;

import com.maximquest.quest.QuestManager;

/** Remembers player-placed blocks so placing and re-breaking them doesn't count. */
@Mixin(BlockItem.class)
public class BlockItemMixin {
	@Inject(method = "place", at = @At("RETURN"))
	private void maximquest$trackPlacement(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> info) {
		if (info.getReturnValue().consumesAction() && context.getLevel() instanceof ServerLevel level) {
			QuestManager.onBlockPlaced(level, context.getClickedPos());
		}
	}
}

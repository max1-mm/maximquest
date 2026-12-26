package com.maximquest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;

import com.maximquest.quest.QuestManager;

@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
	@Inject(method = "awardStat(Lnet/minecraft/stats/Stat;I)V", at = @At("HEAD"))
	private void maximquest$trackStat(Stat<?> stat, int amount, CallbackInfo info) {
		QuestManager.onStat((ServerPlayer) (Object) this, stat, amount);
	}
}

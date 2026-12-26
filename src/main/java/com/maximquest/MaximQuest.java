package com.maximquest;

import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import com.maximquest.market.AuctionMenus;
import com.maximquest.quest.PinnedBars;
import com.maximquest.quest.QuestBoard;
import com.maximquest.quest.QuestManager;

public class MaximQuest implements ModInitializer {
	public static final String MOD_ID = "maximquest";

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				QuestManager.onBlockBroken(serverPlayer, pos, state);
			}
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> QuestManager.onJoin(handler.getPlayer()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			PinnedBars.clear(handler.getPlayer().getUUID());
			AuctionMenus.forget(handler.getPlayer().getUUID());
		});

		// Respawning drops the old player object, so rebuild the bars on the next tick.
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> PinnedBars.clear(newPlayer.getUUID()));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			AuctionMenus.runQueued();
			QuestManager.tick(server);
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
			dispatcher.register(Commands.literal("ah").executes(context -> {
				AuctionMenus.openBrowser(context.getSource().getPlayerOrException());
				return 1;
			}));

			dispatcher.register(Commands.literal("quests")
					.executes(context -> {
						QuestBoard.open(context.getSource().getPlayerOrException());
						return 1;
					})
					// Operator-only helpers for testing.
					.then(Commands.literal("complete")
							.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
							.executes(context -> {
								QuestManager.debugComplete(context.getSource().getPlayerOrException());
								return 1;
							}))
					.then(Commands.literal("refresh")
							.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
							.executes(context -> {
								QuestManager.debugRefresh(context.getSource().getPlayerOrException());
								return 1;
							})));
		});
	}
}

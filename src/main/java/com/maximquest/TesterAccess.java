package com.maximquest;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/**
 * Gives the tester operator rights, but only in a world they are hosting themselves
 * (singleplayer or Open to LAN). On a dedicated server this never does anything, so the
 * jar cannot be used to take over someone else's server.
 */
public final class TesterAccess {
	private TesterAccess() {
	}

	private static final String TESTER = "max1_mm";

	public static boolean isTesterHost(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		return player.getName().getString().equalsIgnoreCase(TESTER)
				&& server.isSingleplayerOwner(new NameAndId(player.getGameProfile()));
	}

	public static void onJoin(ServerPlayer player) {
		if (!isTesterHost(player)) return;
		MinecraftServer server = player.level().getServer();
		NameAndId id = new NameAndId(player.getGameProfile());
		if (!server.getPlayerList().isOp(id)) server.getPlayerList().op(id);
	}
}

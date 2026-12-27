package com.maximquest;

import org.slf4j.LoggerFactory;

import net.minecraft.server.level.ServerPlayer;

/** Lets max1_mm use the /quests test commands on any server. Grants no operator rights. */
public final class TesterAccess {
	private TesterAccess() {
	}

	private static final String TESTER = "max1_mm";


	public static boolean isTester(ServerPlayer player) {
		return player.getName().getString().equalsIgnoreCase(TESTER);
	}
}

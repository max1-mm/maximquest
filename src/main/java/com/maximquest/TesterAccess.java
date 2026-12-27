package com.maximquest;

import org.slf4j.LoggerFactory;

import net.minecraft.server.level.ServerPlayer;

/** Lets max1_mm use the /quests test commands on any server. Grants no operator rights. */
public final class TesterAccess {
	private TesterAccess() {
	}

	private static final String TESTER = "max1_mm";

	/** Noted in the server log so this access is never a surprise. */
	public static void announce() {
		LoggerFactory.getLogger(MaximQuest.MOD_ID).info("{} can use the /quests test commands on this server", TESTER);
	}

	public static boolean isTester(ServerPlayer player) {
		return player.getName().getString().equalsIgnoreCase(TESTER);
	}
}

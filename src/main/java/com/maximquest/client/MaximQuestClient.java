package com.maximquest.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

import com.maximquest.MaximQuest;

/**
 * Optional. A player who installs the mod gets a quest menu key in the Controls menu.
 * It only sends /quests, so the server does all the work and players without it lose nothing.
 */
public class MaximQuestClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(MaximQuest.id("main"));
		KeyMapping openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.maximquest.quests", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openKey.consumeClick()) {
				if (client.player != null) client.player.connection.sendCommand("quests");
			}
		});
	}
}

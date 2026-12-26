package com.maximquest.quest;

public enum QuestType {
	CRAFT("Craft"),
	MINE("Mine"),
	FORAGE("Gather"),
	COLLECT("Find"),
	KILL("Kill");

	public final String verb;

	QuestType(String verb) {
		this.verb = verb;
	}

	/** Whether the items are taken from the player when the quest is claimed. */
	public boolean consumesItems() {
		return this == CRAFT || this == COLLECT;
	}
}

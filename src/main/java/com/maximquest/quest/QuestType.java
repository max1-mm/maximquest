package com.maximquest.quest;

public enum QuestType {
	CRAFT("Craft", "crafted"),
	MINE("Mine", "mined"),
	FORAGE("Gather", "foraged"),
	COLLECT("Find", "found"),
	KILL("Kill", "killed");

	public final String verb;

	/** Used in the completion message. */
	public final String past;

	QuestType(String verb, String past) {
		this.verb = verb;
		this.past = past;
	}

	/** Whether the items are taken from the player when the quest is claimed. */
	public boolean consumesItems() {
		return this == CRAFT || this == COLLECT;
	}
}

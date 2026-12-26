package com.maximquest.quest;

public enum Rarity {
	// label, spawn weight, colour on light menu, colour on dark HUD, XP range
	COMMON("Common", 40, 0xFF404040, 0xFFFFFFFF, 30, 80),
	UNCOMMON("Uncommon", 27, 0xFF1C6B1C, 0xFF55FF55, 90, 180),
	RARE("Rare", 18, 0xFF2038B0, 0xFF7799FF, 220, 400),
	EPIC("Epic", 9, 0xFF6E1F99, 0xFFCC77FF, 450, 800),
	LEGENDARY("Legendary", 4.5, 0xFF8A5200, 0xFFFFAA00, 900, 1600),
	MYTHIC("Mythic", 1.5, 0xFFA00F60, 0xFFFF55CC, 2000, 3500);

	public final String label;
	public final double weight;
	public final int menuColor;
	public final int hudColor;
	public final int minXp;
	public final int maxXp;

	Rarity(String label, double weight, int menuColor, int hudColor, int minXp, int maxXp) {
		this.label = label;
		this.weight = weight;
		this.menuColor = menuColor;
		this.hudColor = hudColor;
		this.minXp = minXp;
		this.maxXp = maxXp;
	}
}

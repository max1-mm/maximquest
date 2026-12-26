# MaximQuest (Fabric, Minecraft 26.3)

## Build on GitHub
Every push builds the mod. Open the **Actions** tab, click the latest run, and download **MaximQuest**
under Artifacts. Unzip it to get the jar.

## Build on your own computer
1. Install **JDK 25**.
2. Open a terminal in this folder.
   - Windows: `gradlew.bat build`
   - macOS / Linux: `./gradlew build` (run `chmod +x gradlew` first if needed)
3. The mod is `build/libs/MaximQuest-1.1.0.jar`.

The first build downloads Minecraft, so it takes a while.

## Server
1. Set up a **Fabric** server for 26.3 (Java 25).
2. Put the MaximQuest jar and **Fabric API** in the server's `mods` folder, then restart.
3. Players install nothing. They can join with the normal 26.3 game.

Aternos does not accept custom mod uploads. Use a host that does, or your own computer.

## Quests
- `/quests` opens the board.
- Click a quest to pin it (up to 5). Pinned quests show as bars at the top of the screen.
- Reroll swaps an unfinished quest (5 minute cooldown).
- Mining and gathering: survival only, correct tool required, blocks you placed don't count.
- Craft and Find quests take the items when claimed. Enchanted, damaged or renamed items are never taken.
- Kills count when you deal the final blow.

## Auction house
- `/ah` opens the listings. The left column filters by category.
- Bottom row: previous, search, create, manage, claim earnings, sort, next.
- Creating: click a stack in your inventory (right-click adds one at a time), pick the item you want,
  set the quantity, confirm.
- Picking an item: browse the pages, search by name (English), or click one in your inventory.
- Buyers pay with unenchanted, undamaged items. Your earnings wait under **Claim Earnings**.
- Limit: 28 listings per player. Listings don't expire.

## Testing (needs cheats / operator)
- `/quests refresh` rolls a new board.
- `/quests complete` fills progress on everything except Find quests.

## Balancing
All quests, rarity odds and loot tables are in
`src/main/java/com/maximquest/quest/QuestPool.java` and `Rarity.java`.

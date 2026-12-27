## Server
1. Set up a **Fabric** server for 26.3 (Java 25).
2. Put the MaximQuest jar and **Fabric API** in the server's `mods` folder, then restart.
3. Players install nothing. They can join with the normal 26.3 game.


## Quests
- `/quests` opens the board.
- `/quests messages on|off` turns completion, Skip Token, milestone and market notifications on or off.
- Optional: a player who also installs the mod gets **Open Quest Board** (**J**) in the Controls menu.
- Or press **Quick Actions** (**G** by default) and click Quest Board. Each player can rebind it under
  Options > Controls > Key Binds.
- When you claim a quest, choose the items or the XP.
- Click a quest to pin it (up to 5). Pinned quests show as bars at the top of the screen.
- Every 10 minutes in the world earns a Skip Token. One token swaps an unfinished quest.
- A milestone every 15 claimed quests: **Milestones** on the quest board.
- Rarer quests get more common as you claim more, up to 150 quests.
- Mining and gathering: survival only, correct tool required, blocks you placed don't count.
- Craft and Find quests take the items when claimed. Enchanted, damaged or renamed items are never taken.
- Kills count when you deal the final blow.

## Auction house
- `/ah` opens the sell orders. The button beside the bottom-left corner switches to buy orders.
- The left column filters by category. Bottom row: switch, previous, search, create, manage, claim, sort, next.
- **Sell order:** click a stack in your inventory, pick the item you want, set the quantity, confirm.
- **Buy order:** pick the item you want, click your payment in your inventory, set both quantities, confirm.
  Gear can require enchantments (one item per order). The payment is held until filled or cancelled.
- Payments, and items for buy orders without enchantments, must be unenchanted, undamaged and not renamed.
- Enchanted orders accept undamaged, uncursed gear with at least the requested levels.
- Limit: 28 orders per player. Orders don't expire.

## Balancing
All quests, rarity odds and loot tables are in
`src/main/java/com/maximquest/quest/QuestPool.java` and `Rarity.java`.

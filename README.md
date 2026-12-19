<p align="center">
  <img src=".github/icon.png" alt="RexCustomEnchants" width="128">
</p>

# RexCustomEnchants

Custom enchants for Paper, Purpur, and Folia. 87 balanced enchants for swords, axes, maces, tridents, bows, crossbows, armor, tools and fishing rods, with enchant books that have success and destroy rates, dust, scrolls, slot orbs, an enchanter, a tinkerer and an alchemist. Every enchant is written in plain YAML, so you can change it or make your own without code.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.21%2B-62B47A?style=for-the-badge" alt="Minecraft 1.21+">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-9b5cff?style=for-the-badge" alt="Folia supported">
</p>

## Why this one

- **Works on Folia**, and on Paper and Purpur from 1.21 up. No NMS, no extra core plugin, no ProtocolLib or PacketEvents.
- **Nothing to set up.** Enchants are stored on the item itself, so there is no database, nothing to migrate, and items keep working across servers on a network.
- **No dupes.** Books, dust and scrolls only work on single items, menus block collecting, hotbar swaps and dropping, and every input goes back to the player when a menu closes.
- **Plays nice with other plugins.** Area mining and vein mining break each block as the player, so WorldGuard, claims and mine plugins (RexMines included) see every block. Combat enchants skip hits that a region or another plugin cancelled.
- **No free loot.** Double drops ignore blocks a player placed, and never multiply the block itself, so ore can't be placed and mined again forever.
- **Clear errors.** A typo in an enchant file names the enchant, the line and what to fix, and only that enchant is skipped.
- **Your lore stays.** The plugin keeps track of the lines it wrote and never touches lore from players or other plugins.

## Features

- 87 enchants in 5 rarities: common, uncommon, rare, epic, legendary
- Enchant books with a success and destroy rate rolled from the rarity
- Drag a book onto an item in your inventory to apply it. Same book again raises the level
- Magic dust raises a book's success rate. Mystery dust opens into a random amount
- White scroll protects an item from one failed book, holy scroll keeps it on death once
- Black scroll takes a random enchant off an item and gives it back as a book
- Transmog scroll sorts enchants by rarity, randomizer scroll rerolls a book's success rate
- Slot orbs raise how many custom enchants an item can hold
- `/enchanter` to buy random books, `/tinkerer` to trade books and gear for dust and experience, `/alchemist` to combine two books into a higher level or two dusts into one
- `/enchants` browses every enchant with its description, rarity and items, with a rarity filter
- Books also come from the enchanting table, loot chests, hostile mobs and fishing (all optional)
- Anvil merges custom enchants of two items like vanilla does, grindstone removes them
- Pay in experience levels, experience points or Vault money
- PlaceholderAPI placeholders, an API and events for developers
- Messages, items, menus and sounds are all in `config.yml`, written in MiniMessage

## Requirements

- Java 21
- Paper, Purpur, or Folia 1.21 or newer
- Vault and an economy plugin, optional, for money prices and the Greed and Prospector enchants
- PlaceholderAPI, optional

## Install

1. Put the jar in `plugins/`
2. Restart
3. Change what you like in `plugins/RexCustomEnchants/config.yml` and the files in `plugins/RexCustomEnchants/enchants/`
4. Run `/ce reload`

## How players use it

1. Get a book from `/enchanter`, a loot chest, the enchanting table, a mob or fishing
2. Open your inventory, pick up the book and click it onto the item
3. The book rolls its success rate. On a fail the book is used up, and the destroy rate rolls: a destroyed item is gone unless it has a white scroll
4. Put magic dust on a book first to raise its success rate

Items show their enchants at the top of the lore, then how many enchant slots are used. Each item starts with `slots.default` slots (6), and orbs add more up to `slots.max` (12).

## Commands

| Command | What it does | Permission |
| --- | --- | --- |
| `/ce` | Opens the enchanter | `rexcustomenchants.enchanter` |
| `/ce help` | Shows the commands | |
| `/ce info` | Lists the enchants on your held item | |
| `/ce list` | Lists every enchant in chat | |
| `/enchanter` | Buy random books by rarity | `rexcustomenchants.enchanter` |
| `/tinkerer` | Trade books for mystery dust and gear for experience | `rexcustomenchants.tinkerer` |
| `/alchemist` | Combine two books or two dusts | `rexcustomenchants.alchemist` |
| `/enchants` | Browse every enchant | `rexcustomenchants.list` |
| `/ce give <player> <enchant> [level]` | Adds an enchant to the player's held item | `rexcustomenchants.admin` |
| `/ce remove <player> <enchant>` | Removes one enchant from the held item | `rexcustomenchants.admin` |
| `/ce clear <player>` | Removes every custom enchant from the held item | `rexcustomenchants.admin` |
| `/ce book <player> <enchant> [level] [success] [destroy] [amount]` | Gives a book. Leave out the rates to roll them | `rexcustomenchants.admin` |
| `/ce randombook <player> <rarity> [amount]` | Gives random books of a rarity | `rexcustomenchants.admin` |
| `/ce dust <player> <rarity\|any> <percent> [amount]` | Gives dust | `rexcustomenchants.admin` |
| `/ce mysterydust <player> <rarity> [amount]` | Gives mystery dust | `rexcustomenchants.admin` |
| `/ce scroll <player> <white\|black\|transmog\|holy\|randomizer> [amount]` | Gives scrolls | `rexcustomenchants.admin` |
| `/ce orb <player> <slots> [amount]` | Gives slot orbs | `rexcustomenchants.admin` |
| `/ce reload` | Reloads the config and enchant files | `rexcustomenchants.reload` |

`/ce` also works as `/rce` and `/customenchants`. The give commands work from the console, so crates, shops and quest plugins can hand out books and dust.

## Permissions

| Permission | Default | What it allows |
| --- | --- | --- |
| `rexcustomenchants.use` | everyone | Apply books, dust, scrolls and orbs, open mystery dust |
| `rexcustomenchants.enchanter` | everyone | `/enchanter` |
| `rexcustomenchants.tinkerer` | everyone | `/tinkerer` |
| `rexcustomenchants.alchemist` | everyone | `/alchemist` |
| `rexcustomenchants.list` | everyone | `/enchants` |
| `rexcustomenchants.slots.<number>` | nobody | That many base enchant slots instead of `slots.default` |
| `rexcustomenchants.admin` | op | Admin commands, and right click in `/enchants` for a free max level book |
| `rexcustomenchants.reload` | op | `/ce reload` |

## Enchants

| Rarity | Enchants |
| --- | --- |
| Common | Venom, Inferno, Weakening, Clarity, Hardened, Haste, Treasure, Durable, Fish Fry, Toxic |
| Uncommon | Bleed, Frostbite, Undead Bane, Uppercut, Wisdom, Collector, Aquatic, Molten, Frozen, Swiftness, Springs, Infernal Ward, Blast Ward, Telepathy, Scholar, Harvester, Angler, Reel, Glacial, Hunter, Recovery, Piercing Gaze |
| Rare | Blind, Confusion, Withering, Cripple, Monster Hunter, Obliterate, Shatter, Headhunter, Greed, Impact, Nourish, Focus, Spiked, Armored, Fire Ward, Cushion, Regrowth, Deflect, Guardian, Smelting, Prospector, Self Repair, Lucky Catch, Sniper, Withering Shot, Grapple, Tidal |
| Epic | Lifesteal, Paralyze, Thunderstrike, Berserk, Cleave, Reaper, Guard Break, Overload, Valor, Ender Shift, Stomp, Angelic, Cleanse, Explosive, Vein Miner, Lumberjack, Prosperity, Blast, Storm Caller |
| Legendary | Executioner, Gladiator, Blood Aura, Last Stand, Evasion, Phoenix, Excavator, Marksman, Volley |

Use `/enchants` in game to read what each one does at every level.

## Making your own enchants

Every `.yml` file in `plugins/RexCustomEnchants/enchants/` is loaded. An enchant is a list of triggers, and each trigger has a chance, a cooldown, conditions and effects:

```yaml
frost_aspect:
  name: Frost Aspect
  description:
    - '{chance}% chance to slow your target.'
  rarity: rare
  max-level: 3
  applies-to: [SWORD, AXE]
  conflicts: [inferno]
  triggers:
    - trigger: ATTACK
      chance: '{10 + 5 * level}'
      cooldown: 3
      conditions: ['TARGET_IS:PLAYER', '!SNEAKING']
      effects:
        - 'POTION:SLOWNESS:{level - 1}:60 @Victim'
        - 'PARTICLE:SNOWFLAKE:15 @Victim'
        - 'MESSAGE:<aqua>You froze {victim}! @Self'
```

Numbers can be math in braces, like `{level * 5}` or `{min(level, 3)}`. The variables are `level`, `damage` (damage triggers only), `health`, `max_health`, `target_health`, `target_max_health` and `distance`.

**Triggers:** `ATTACK`, `DEFENSE`, `BOW`, `SHOOT`, `MINING`, `KILL`, `DEATH`, `FALL`, `FIRE`, `EXPLOSION`, `PROJECTILE_DEFENSE`, `PASSIVE` (every second while worn or held), `FISHING`, `ITEM_DAMAGE`, `SNEAK`

**Targets:** `@Self`, `@Victim`, `@Attacker`, `@Nearby:<radius>`

**Effects:** `POTION:<type>:<amplifier>:<ticks>`, `CURE`, `HEAL:<amount>`, `LIFESTEAL:<percent>`, `FEED:<food>:<saturation>`, `DAMAGE_MULTIPLIER:<x>`, `DAMAGE_REDUCTION:<0-1>`, `EXTRA_DAMAGE:<amount>`, `DAMAGE:<amount>`, `REFLECT:<0-1>`, `CANCEL_EVENT`, `DOT:<damage>:<times>:<ticks>`, `DAMAGE_ARMOR:<amount>`, `IGNITE:<ticks>`, `EXTINGUISH`, `FREEZE:<ticks>`, `LIGHTNING:<damage>`, `KNOCKBACK:<power>`, `PULL:<power>`, `LAUNCH:<power>`, `EXPLODE:<power>`, `MESSAGE:<text>`, `ACTIONBAR:<text>`, `TITLE:<title>:<subtitle>`, `SOUND:<key>:<volume>:<pitch>`, `PARTICLE:<name>:<count>`, `COMMAND:<console command>`, `EXP:<points>`, `EXP_MULTIPLIER:<x>`, `MONEY:<amount>`, `DROP_HEAD`, `REPAIR:<amount>`, `TELEPATHY`, `AUTO_SMELT`, `REPLANT`, `DOUBLE_DROPS:<x>`, `VEIN_MINE:<blocks>`, `AREA_MINE:<radius>:<depth>`, `VOLLEY:<arrows>`, `REFUND_AMMO`

**Conditions** (put `!` in front to flip one): `TARGET_IS:<PLAYER|MOB|HOSTILE|ANIMAL|UNDEAD|ARTHROPOD|BOSS|entity type>`, `HEALTH_BELOW:<percent>`, `HEALTH_ABOVE`, `TARGET_HEALTH_BELOW`, `TARGET_HEALTH_ABOVE`, `SNEAKING`, `IN_WATER`, `ON_GROUND`, `BLOCKING`, `BURNING`, `TARGET_BURNING`, `DAY`, `NIGHT`, `RAINING`, `WORLD:<names>`, `BIOME:<names>`, `BLOCK:<materials>`, `DISTANCE_ABOVE:<blocks>`, `DISTANCE_BELOW`, `ATTACKER_HOLDING:<materials>`, `TARGET_HOLDING`, `PERMISSION:<node>`, `Y_ABOVE`, `Y_BELOW`, `LIGHT_BELOW`, `LIGHT_ABOVE`. Names take `*` as a wildcard, like `BLOCK:*_ORE`.

`COMMAND` and `MESSAGE` understand `{player}`, `{victim}`, `{level}`, `{enchant}` and `{damage}`.

## Placeholders

With PlaceholderAPI:

| Placeholder | Shows |
| --- | --- |
| `%rexcustomenchants_held_count%` | Custom enchants on the held item |
| `%rexcustomenchants_held_max_slots%` | Enchant slots of the held item |
| `%rexcustomenchants_held_list%` | The held item's enchants, like `Lifesteal 3, Bleed 1` |
| `%rexcustomenchants_level_<enchant>%` | Highest level of an enchant on the held item or armor |
| `%rexcustomenchants_has_<enchant>%` | `true` or `false` |
| `%rexcustomenchants_total%` | How many enchants are loaded |

## For developers

```java
RexCustomEnchantsAPI api = RexCustomEnchantsAPI.get();
int level = api.getLevel(item, "lifesteal");
api.setEnchant(item, "telepathy", 1);
ItemStack book = api.createBook("vein_miner", 3, 100, 0);

// A new effect type that enchant files can use, for example 'SHOUT:hello @Self'
api.registerEffect("SHOUT", (ctx, line) -> ctx.player.sendMessage(line.rest(0)));
```

Events: `EnchantApplyEvent` (a book is about to roll, you can change its rates or cancel it) and `EnchantTriggerEvent` (an enchant is about to run its effects, cancel it to stop them, for example in a minigame).

## Works well with

- **RexMines:** area and vein mining count every block, so mine resets and block counters stay right
- **RexCrates, RexShop, RexQuests:** hand out books, dust and scrolls with the `/ce` give commands from the console
- **RexAuctions:** books and enchanted items keep everything when sold

## License

AGPL-3.0

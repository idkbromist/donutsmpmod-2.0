# Donut Shop (Fabric, Minecraft Java 1.21.11)

Donut SMP-inspired `/shop` and `/sell` chest-GUI economy. Fully server-side GUIs
(vanilla `GenericContainerScreenHandler`), so unmodded clients can join a server
running this mod. Works in singleplayer (integrated server) and multiplayer.

## Build
Requires JDK 21.

    ./gradlew build        # Windows: gradlew.bat build

The mod jar is `build/libs/donutshop-1.0.0.jar` (not the `-sources` one).
Put it in `mods/` with Fabric Loader + Fabric API for 1.21.11.

If Gradle reports that a version in `gradle.properties` doesn't exist, copy the current
numbers for 1.21.11 from https://fabricmc.net/develop (the project uses Yarn mappings,
the last release line that has them).

## Commands
| Command | Who | What |
|---|---|---|
| `/shop` | everyone | category menu -> item pages -> purchase confirmation (x1/8/16/32/64) |
| `/sell` | everyone | drop items in the top 45 slots, live payout on Confirm |
| `/bal [player]` (`/balance`) | everyone | show balance |
| `/ah` | everyone | auction house (browse, buy, Your Listings, sort) |
| `/ah <item>` | everyone | search listings, e.g. `/ah diamond sword` |
| `/ah sell <price>` | everyone | list the item in your hand (prices accept k/m/b, e.g. `850k`) |
| `/orders` or `/order` | everyone | buy-order board: fill orders for money, Your Orders (collect / cancel) |
| `/order <item>` | everyone | search orders |
| `/order new <item> <amount> <price each>` | everyone | place a buy order, then pick required enchantments (vanilla max levels) |
| `/shopadmin reload` | op (level 2) | re-read `config/donutshop.json`, add newly found items |
| `/shopadmin setbuy <item> <price>` | op | set buy price (also re-adds removed / un-blacklists buy) |
| `/shopadmin setsell <item> <price>` | op | set sell price |
| `/shopadmin remove <item>` | op | remove item from shop entirely |
| `/shopadmin blacklist <buy\|sell\|both> <item>` | op | block buying and/or selling |
| `/shopadmin trim <enabled> <chance 0-100>` | op | random armor trim settings (default 55%) |
| `/shopadmin durability <enabled> <min> <max>` | op | random durability % range (default 45-100) |
| `/shopadmin enchants <item>` | op | GUI: compatible enchants only, levels 1-4, conflicts blocked |
| `/shopadmin givemoney <amount> [player]` | op | add money |

In singleplayer, `/shopadmin` needs cheats enabled (or open to LAN with cheats).

## Shop, gear and enchantments
* Armor, tools, weapons, bows, tridents, maces, elytra, shields... are sold **enchanted with vanilla max levels**
  (e.g. Protection IV + Unbreaking III + Mending). Change per item with `/shopadmin enchants <item>` or in the JSON.
* Enchant levels are capped at each enchantment's vanilla maximum.
* A 2% tax (config `taxPercent`) is paid by the buyer on `/ah` purchases and when placing orders.
  Selling with `/sell` and filling orders is tax free.

## Data
* Config: `config/donutshop.json` (starting balance, trim/durability settings, blacklists,
  every item's category / buy / sell / enchants). Generated on first start.
* Auction listings and orders: saved per world (`donutshop_market`).
* Balances: saved per world with Minecraft's `PersistentState` (`data/donutshop_economy.dat`).

## Notes
* Operator/unobtainable items (bedrock, barrier, command blocks, debug stick, spawners,
  structure blocks, spawn eggs, infested blocks, etc.) are hard-blacklisted in code and
  can never be bought or sold, even by editing the JSON.
* Default prices are heuristics; tune them in the JSON.
* Enchant levels are capped at 4 in the admin GUI (and also by each enchantment's vanilla max).

# numismaticsTax

Vendor taxes and minimum prices for Create: Numismatics 1.1.0 (NeoForge 1.21.1, Create 6.0.10).
Install on **both** the server and every client.

## Build

    ./gradlew build        (Windows: gradlew.bat build)     needs Java 21 and internet

The jar appears in `build/libs/`. Pushing to GitHub also builds it (Actions tab, artifact "mod-jar").

**Status:** this has not been compiled against Minecraft or run in game yet. See "First test".

## Rules

* Only normal vendors are affected. Creative vendors are not taxed and have no minimum.
  Salepoints and depositors are not affected.
* The seller sets the price **before** tax. Tax = price x rate, rounded **up** to a whole spur,
  calculated per trade (a shift-click bulk buy is several trades).
* Sell mode: the buyer pays price + tax; the shop receives the price.
* Buy mode: the player handing in items receives the price; the shop owner pays price + tax.
* Coins: a buyer may use any coins that add up to exactly the total (no change is given).
* Rate priority: exact item, then tag (highest wins if several match), then `@mod`, then default.
  `#food` means anything edible. Other tags are written in full, e.g. `#c:ingots`.
* Minimum prices are per single item, before tax: a trade of 4 needs 4 x the minimum.
  A vendor priced below it refuses to trade, in both modes.

## Trades (only if Simple Trading 1.2.x is installed)

* Each completed trade is taxed 2 cogs in total. Cancelled trades are free.
* A button under the ready buttons cycles: split equally / you pay it all / the other player pays it all.
  Changing it sets both players back to Not Ready.
* Coins in the player's inventory are used first, then their Numismatics bank account. A larger coin is
  broken (change returned) only if the bank can't cover the rest.
* If either player can't pay, nothing is taken and the trade stays open.
* Amount: `config/numismaticstax/trading.json`, e.g. `{ "tradeTaxAmount": 2, "tradeTaxCoin": "cog" }`
  (coins: spur, bevel, sprocket, cog, crown, sun; 0 turns it off). Apply with `/numismaticstax reload`.
  An odd number of spurs split equally rounds both halves up.

## Commands (NeoForge permission nodes, so LuckPerms works)

| Command | Node | Default |
|---|---|---|
| `/numismaticstax admin` (GUI), `reload` | `numismaticstax.admin` | op level 2 |
| `/numismaticstax treasury` | `numismaticstax.treasury.view` | op level 2 |
| `/numismaticstax treasury withdraw <amount>` | `numismaticstax.treasury.withdraw` | op level 2 |
| `/numismaticstax card` | `numismaticstax.treasury.card` | op level 2 |

Example: `/lp group treasurer permission set numismaticstax.treasury.card true`

## Treasury

Tax goes to a Numismatics shared account called "Server Treasury", saved with the world.
Its trust list is kept equal to the online players who have `treasury.card`, refreshed every 5 seconds.
A card only works for those players, so a lost or stolen card is useless to anyone else.
Because access needs the player to be online, their vendors can't spend treasury money while they are offline.

## Config

`config/numismaticstax/pricing.json` (previous version kept as `pricing.json.bak`):

    {
      "defaultTaxPercent": 10,
      "taxRates": { "#food": 23, "@create": 10 },
      "minimumPrices": { "minecraft:diamond": 64 }
    }

The default rate on first start is 10%. To move the folder, change `FOLDER` in `ConfigStore.java`.

## First test

1. Set a sell vendor to 13 spurs with a food item at 23%: it should show 13 / 3 / 16.
2. Buy from another account with a card, then with loose coins; check `/numismaticstax treasury`.
3. Repeat with a buy-mode vendor and shift-click bulk trades.
4. Check a creative vendor is unchanged, and that a price below a minimum is refused.
5. Join a dedicated server (not only single player) and open the admin GUI.
6. Remove `treasury.card` from a player and confirm their card stops working.
7. With Simple Trading: trade with coins in the inventory, then with only bank money, then with neither.
8. Press ready, change who pays: both must be Not Ready again. Also start the game without Simple Trading.

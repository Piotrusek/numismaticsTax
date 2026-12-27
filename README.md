# numismaticsTax

Vendor taxes and minimum prices for Create: Numismatics 1.1.0
Install required on server and client.

## Build

    ./gradlew build        (Windows: gradlew.bat build)     needs Java 21 and internet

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

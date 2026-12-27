package piotrusek.numismatics.taxation;

import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.backend.IDeductable;
import dev.ithundxr.createnumismatics.content.backend.ReasonHolder;
import dev.ithundxr.createnumismatics.content.backend.behaviours.SliderStylePriceBehaviour;
import dev.ithundxr.createnumismatics.content.coins.CoinItem;
import dev.ithundxr.createnumismatics.content.coins.DiscreteCoinBag;
import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import dev.ithundxr.createnumismatics.util.ItemUtil;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import piotrusek.numismatics.taxation.pricing.Money;
import piotrusek.numismatics.taxation.pricing.PriceRules;

/** Connects the pricing rules to Numismatics vendors. Used by both sides for quotes. */
public final class VendorTax {
    private VendorTax() {}

    public static ItemStack tradedItem(VendorBlockEntity vendor) {
        if (vendor.filterActsSpecial()) {
            ItemStack stock = vendor.getStackToSell();
            return stock.isEmpty() ? vendor.getDisplayItem() : stock;
        }
        return vendor.getFilterItem();
    }

    /** Null when the vendor has no trade item yet. */
    public static PriceRules.Quote quote(VendorBlockEntity vendor, PriceRules rules) {
        ItemStack item = tradedItem(vendor);
        if (item.isEmpty()) return null;
        Set<String> tags = new HashSet<>();
        item.getTags().forEach(tag -> tags.add("#" + tag.location()));
        if (item.has(DataComponents.FOOD) || tags.contains("#c:foods")) tags.add("#food");
        return rules.quote(BuiltInRegistries.ITEM.getKey(item.getItem()).toString(), tags,
                Math.max(0, vendor.getTotalPrice()), vendor.getFilterItem().getCount(), vendor.isCreativeVendor());
    }

    public static Component belowMinimumMessage(PriceRules.Quote quote) {
        return Component.translatable("numismaticstax.below_minimum", MoneyText.of(quote.minimum()));
    }

    private static int[] coinValues() {
        Coin[] coins = Coin.values();
        int[] values = new int[coins.length];
        for (int i = 0; i < coins.length; i++) values[i] = coins[i].value;
        return values;
    }

    /** Sell mode: the buyer pays the price, the shop gets it minus tax. Returns the number of trades paid. */
    public static int sell(VendorBlockEntity vendor, Player player, InteractionHand hand, ReasonHolder reason, int maxTrades) {
        PriceRules.Quote quote = quote(vendor, ConfigStore.rules());
        if (quote == null) return 0;
        if (quote.belowMinimum()) {
            reason.setMessage(Component.translatable("numismaticstax.below_minimum", MoneyText.of(quote.minimum())));
            return 0;
        }
        int price = (int) quote.base();

        int trades = 0;
        while (trades < maxTrades) {
            IDeductable card = IDeductable.get(player.getItemInHand(hand), player, reason);
            boolean paid = card != null ? card.deduct(price, reason) : takeCoins(player, price);
            if (!paid) break;
            long net = quote.net();
            for (Coin coin : Coin.valuesHighToLow()) {
                if (net >= coin.value) vendor.addCoin(coin, (int) (net / coin.value));
                net %= coin.value;
            }
            if (quote.tax() > 0) Treasury.collect(quote.tax());
            trades++;
        }
        return trades;
    }

    /** Any mix of inventory coins that adds up to exactly the price. */
    private static boolean takeCoins(Player player, int amount) {
        Coin[] coins = Coin.values();
        int[] have = new int[coins.length];
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof CoinItem coin) have[coin.coin.ordinal()] += stack.getCount();
        }
        int[] take = Money.exact(amount, coinValues(), have);
        if (take == null) return false;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof CoinItem coin) {
                int used = Math.min(take[coin.coin.ordinal()], stack.getCount());
                take[coin.coin.ordinal()] -= used;
                stack.shrink(used);
            }
        }
        return true;
    }

    /** Buy mode: hands the player who sold items the price minus tax, for one trade. */
    public static void payPlayer(VendorBlockEntity vendor, Player player) {
        PriceRules.Quote quote = quote(vendor, ConfigStore.rules());
        if (quote == null) return;
        long net = quote.net();
        for (Coin coin : Coin.valuesHighToLow()) {
            long count = net / coin.value;
            net %= coin.value;
            while (count > 0) {
                int part = (int) Math.min(count, 64);
                ItemUtil.givePlayerItem(player, coin.asStack(part));
                count -= part;
            }
        }
    }

    /**
     * Buy mode: the shop owner pays the listed price; the tax part of it goes to the treasury.
     * Returns the number of trades the owner can afford, and takes the money unless simulating.
     */
    public static int buy(VendorBlockEntity vendor, SliderStylePriceBehaviour price, DiscreteCoinBag storage,
                          IDeductable card, int maxTrades, boolean simulate, ReasonHolder reason) {
        PriceRules.Quote quote = quote(vendor, ConfigStore.rules());
        if (quote == null || quote.belowMinimum() || maxTrades <= 0) return 0;

        Coin[] coins = Coin.values();
        int[] listed = new int[coins.length];
        int[] stored = new int[coins.length];
        for (int i = 0; i < coins.length; i++) {
            listed[i] = price.getPrice(coins[i]);
            stored[i] = storage.getDiscrete(coins[i]);
        }
        Money.Payout payout = Money.payout(maxTrades, listed, coinValues(), stored,
                card == null ? 0 : card.getMaxWithdrawal());
        if (simulate || payout.trades() == 0) return payout.trades();

        if (payout.cardSpurs() > 0 && (card == null || !card.deduct((int) payout.cardSpurs(), reason))) return 0;
        for (int i = 0; i < coins.length; i++) {
            int change = payout.coinsLeft()[i] - stored[i];
            if (change > 0) storage.add(coins[i], change);
            else if (change < 0) storage.subtract(coins[i], -change);
        }
        vendor.setChanged();
        if (quote.tax() > 0) Treasury.collect(quote.tax() * payout.trades());
        return payout.trades();
    }
}

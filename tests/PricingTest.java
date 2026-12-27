import java.util.*;
import piotrusek.numismatics.taxation.pricing.CogAmount;
import piotrusek.numismatics.taxation.pricing.Money;
import piotrusek.numismatics.taxation.pricing.PriceRules;
import piotrusek.numismatics.taxation.pricing.TradeSplit;

public class PricingTest {
    static final int[] V = {1, 8, 16, 64, 512, 4096};

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    static long value(int[] coins) {
        long sum = 0;
        for (int i = 0; i < V.length; i++) sum += (long) coins[i] * V[i];
        return sum;
    }

    public static void main(String[] args) {
        var r = new PriceRules(5, Map.of("#food", 23, "@create", 10, "create:wrench", 0, "#c:ingots", 30),
                Map.of("diamond", 64L));
        check(r.quote("minecraft:bread", Set.of("#food"), 100, 1, false).net() == 77, "food");
        check(r.quote("minecraft:bread", Set.of("#food"), 13, 1, false).tax() == 3, "round up");
        check(r.quote("minecraft:stone", Set.of(), 1, 1, false).tax() == 1, "1 spur rounds up");
        check(r.quote("minecraft:stone", Set.of(), 0, 1, false).tax() == 0, "free");
        check(r.quote("create:cogwheel", Set.of(), 100, 1, false).tax() == 10, "mod");
        check(r.quote("create:sweet_roll", Set.of("#food"), 100, 1, false).tax() == 23, "tag beats mod");
        check(r.quote("create:wrench", Set.of("#c:ingots"), 100, 1, false).tax() == 0, "item beats tag");
        check(r.quote("minecraft:x", Set.of("#food", "#c:ingots"), 100, 1, false).percent() == 30, "highest tag");
        check(r.quote("minecraft:stone", Set.of(), 100, 1, false).tax() == 5, "default");
        check(r.quote("minecraft:diamond", Set.of(), 127, 2, false).belowMinimum(), "min per item");
        check(!r.quote("minecraft:diamond", Set.of(), 128, 2, false).belowMinimum(), "min met");
        var c = r.quote("minecraft:diamond", Set.of("#food"), 1, 1, true);
        check(c.tax() == 0 && !c.belowMinimum(), "creative exempt");
        for (String bad : new String[]{"@", "#", "Bad:Item", "a:b:c", ""}) {
            try {
                PriceRules.normalizeRateKey(bad);
                check(false, "accepted " + bad);
            } catch (IllegalArgumentException expected) {
            }
        }

        // exact(): compare against brute force
        Random random = new Random(1);
        for (int n = 0; n < 20000; n++) {
            int[] have = new int[V.length];
            for (int i = 0; i < V.length; i++) have[i] = random.nextInt(i == 0 ? 10 : 4);
            int amount = random.nextInt(2000);
            BitSet sums = new BitSet();
            sums.set(0);
            for (int i = 0; i < V.length; i++) {
                for (int k = 0; k < have[i]; k++) {
                    BitSet next = (BitSet) sums.clone();
                    for (int s = sums.nextSetBit(0); s >= 0; s = sums.nextSetBit(s + 1)) next.set(s + V[i]);
                    sums = next;
                }
            }
            int[] taken = Money.exact(amount, V, have);
            check((taken != null) == sums.get(amount), "exact feasibility " + amount + Arrays.toString(have));
            if (taken != null) check(value(taken) == amount, "exact value");

            int[] left = Money.pay(amount, V, have);
            check((left != null) == (value(have) >= amount), "pay feasibility");
            if (left != null) {
                check(value(have) - value(left) == amount, "pay conserves money");
                for (int count : left) check(count >= 0, "no negative coins");
            }

            int[] price = new int[V.length];
            price[random.nextInt(4)] = random.nextInt(5);
            long card = random.nextInt(500);
            var p = Money.payout(1 + random.nextInt(8), price, V, have, card);
            check(p.cardSpurs() <= card, "card limit");
            check(p.cardSpurs() + value(have) - value(p.coinsLeft()) == p.trades() * value(price),
                    "payout conserves money");
        }
        check(Arrays.equals(TradeSplit.shares(128, TradeSplit.Payer.EQUAL), new long[]{64, 64}), "split");
        check(Arrays.equals(TradeSplit.shares(3, TradeSplit.Payer.EQUAL), new long[]{2, 2}), "odd split");
        check(Arrays.equals(TradeSplit.shares(128, TradeSplit.Payer.B), new long[]{0, 128}), "B pays");
        for (int n = 0; n < 20000; n++) {
            int[] have = new int[V.length];
            for (int i = 0; i < V.length; i++) have[i] = random.nextInt(3);
            long owed = random.nextInt(3000), bank = random.nextInt(600);
            var plan = TradeSplit.plan(owed, V, have, bank);
            check((plan != null) == (value(have) + bank >= owed), "trade affordability");
            if (plan == null) continue;
            check(plan.bank() >= 0 && plan.bank() <= bank && plan.change() >= 0, "trade bounds");
            for (int i = 0; i < V.length; i++) check(plan.coins()[i] <= have[i], "only held coins");
            check(value(plan.coins()) + plan.bank() - plan.change() == owed, "trade conserves money");
        }
        check(TradeSplit.plan(64, V, new int[]{0, 0, 0, 0, 1, 0}, 64).bank() == 64, "bank before breaking a crown");
        check(TradeSplit.plan(64, V, new int[]{0, 0, 0, 1, 0, 0}, 64).bank() == 0, "inventory first");
        check(CogAmount.of(143).equals(new CogAmount(2, 15)), "143 spurs");
        check(CogAmount.of(128).equals(new CogAmount(2, 0)) && CogAmount.of(15).equals(new CogAmount(0, 15)), "cogs");
        var m = new PriceRules(0, Map.of(), Map.of("@create", 5L, "#food", 8L, "#c:ingots", 20L, "apple", 2L, "create:wrench", 0L));
        check(m.minimumFor("minecraft:apple", Set.of("#food")) == 2, "item min beats tag");
        check(m.minimumFor("create:x", Set.of("#food", "#c:ingots")) == 20, "highest tag min");
        check(m.minimumFor("create:x", Set.of("#food")) == 8, "tag min beats mod");
        check(m.minimumFor("create:cog", Set.of()) == 5, "mod min");
        check(m.minimumFor("create:wrench", Set.of()) == 0, "exempt item");
        check(m.minimumFor("minecraft:stone", Set.of()) == 0, "no min");
        check(m.quote("create:cog", Set.of(), 19, 4, false).belowMinimum(), "mod min per item");
        var over = new PriceRules(200, Map.of(), Map.of()).quote("minecraft:stone", Set.of(), 50, 1, false);
        check(over.tax() == 50 && over.net() == 0, "tax capped at price");
        var eight = new PriceRules(23, Map.of(), Map.of()).quote("minecraft:stone", Set.of(), 512, 1, false);
        check(eight.tax() == 118 && eight.net() == 394, "8 cogs at 23%");
        System.out.println("All pricing tests passed");
    }
}

package piotrusek.numismatics.taxation.pricing;

/**
 * Coin arithmetic. Arrays are indexed like Coin.values(): ascending value, and every
 * value divides the next one (1, 8, 16, 64, 512, 4096), which makes greedy selection exact.
 */
public final class Money {
    private Money() {}

    /** Coins to remove so they add up to exactly {@code amount}, or null if impossible. */
    public static int[] exact(long amount, int[] values, int[] available) {
        int[] taken = new int[values.length];
        for (int i = values.length - 1; i >= 0; i--) {
            taken[i] = (int) Math.min(available[i], amount / values[i]);
            amount -= (long) taken[i] * values[i];
        }
        return amount == 0 ? taken : null;
    }

    /** New coin counts after paying {@code amount}, breaking one larger coin if needed. Null if too poor. */
    public static int[] pay(long amount, int[] values, int[] available) {
        int[] left = available.clone();
        for (int i = values.length - 1; i >= 0; i--) {
            int use = (int) Math.min(left[i], amount / values[i]);
            left[i] -= use;
            amount -= (long) use * values[i];
        }
        if (amount == 0) return left;
        for (int i = 0; i < values.length; i++) {
            if (left[i] > 0 && values[i] > amount) {
                left[i]--;
                long change = values[i] - amount;
                for (int j = i - 1; j >= 0; j--) {
                    left[j] += (int) (change / values[j]);
                    change %= values[j];
                }
                return left;
            }
        }
        return null;
    }

    /** What a buy-mode vendor spends: {@code cardSpurs} from its card, the rest from its coin storage. */
    public record Payout(int trades, long cardSpurs, int[] coinsLeft) {}

    /**
     * The seller receives the listed coins; missing coins are covered by the card (as in Numismatics).
     * Tax is charged on top, from the card first and then from stored coins.
     */
    public static Payout payout(int maxTrades, int[] price, long taxPerTrade, int[] values, int[] stored, long cardMax) {
        int[] coins = stored.clone();
        long card = 0;
        int trades = 0;
        while (trades < maxTrades) {
            int[] next = coins.clone();
            long nextCard = card;
            for (int i = 0; i < values.length; i++) {
                int fromStorage = Math.min(next[i], price[i]);
                next[i] -= fromStorage;
                nextCard += (long) (price[i] - fromStorage) * values[i];
            }
            if (nextCard > cardMax) break;
            long taxFromCard = Math.min(taxPerTrade, cardMax - nextCard);
            nextCard += taxFromCard;
            next = pay(taxPerTrade - taxFromCard, values, next);
            if (next == null) break;
            coins = next;
            card = nextCard;
            trades++;
        }
        return new Payout(trades, card, coins);
    }
}

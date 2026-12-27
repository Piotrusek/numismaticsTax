package piotrusek.numismatics.taxation.pricing;

/** Who pays the trade tax, and how one player's share is taken from coins and bank. Pure Java. */
public final class TradeSplit {
    public enum Payer { EQUAL, A, B }

    private TradeSplit() {}

    /** Spurs owed by player A and player B. An odd total rounds both halves up. */
    public static long[] shares(long total, Payer payer) {
        return switch (payer) {
            case A -> new long[]{total, 0};
            case B -> new long[]{0, total};
            case EQUAL -> new long[]{(total + 1) / 2, (total + 1) / 2};
        };
    }

    /** Coins to remove from the inventory, spurs to take from the bank, and spurs of change to hand back. */
    public record Charge(int[] coins, long bank, long change) {}

    /**
     * Inventory coins go first, then the bank. A larger coin is only broken (with change) when the
     * bank can't cover the rest. Null if the player can't afford it. {@code values} is ascending and
     * each value divides the next.
     */
    public static Charge plan(long owed, int[] values, int[] inventory, long bank) {
        int[] take = new int[values.length];
        long rest = owed;
        for (int i = values.length - 1; i >= 0; i--) {
            take[i] = (int) Math.min(inventory[i], rest / values[i]);
            rest -= (long) take[i] * values[i];
        }
        if (rest <= bank) return new Charge(take, rest, 0);
        for (int i = 0; i < values.length; i++) {
            if (inventory[i] > take[i] && values[i] >= rest) {
                take[i]++;
                return new Charge(take, 0, values[i] - rest);
            }
        }
        return null;
    }
}

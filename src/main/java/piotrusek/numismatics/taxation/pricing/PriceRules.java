package piotrusek.numismatics.taxation.pricing;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Tax rates and minimum prices. Pure Java so it can be tested without Minecraft.
 * All money is in spurs. Rates are whole percents.
 *
 * Keys (tax and minimum): "mod:item", "#namespace:tag", "#food" (anything edible) or "@modid".
 * Priority: exact item, then matching tags (highest value wins), then mod, then the default
 * (for minimum prices the default is no minimum).
 */
public record PriceRules(int defaultPercent, Map<String, Integer> rates, Map<String, Long> minimums) {
    public static final int MAX_PERCENT = 10_000;
    public static final long MAX_MINIMUM = 1_000_000_000L;

    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public PriceRules {
        checkRate(defaultPercent, "default");
        Map<String, Integer> r = new TreeMap<>();
        rates.forEach((key, value) -> {
            if (value == null) throw new IllegalArgumentException("Missing rate for " + key);
            checkRate(value, key);
            r.put(normalizeRateKey(key), value);
        });
        Map<String, Long> m = new TreeMap<>();
        minimums.forEach((key, value) -> {
            if (value == null || value < 0 || value > MAX_MINIMUM)
                throw new IllegalArgumentException("Invalid minimum for " + key);
            m.put(normalizeRateKey(key), value);
        });
        rates = Collections.unmodifiableMap(r);
        minimums = Collections.unmodifiableMap(m);
    }

    public static PriceRules initial() {
        return new PriceRules(10, Map.of(), Map.of());
    }

    private static void checkRate(int rate, String key) {
        if (rate < 0 || rate > MAX_PERCENT)
            throw new IllegalArgumentException("Tax for " + key + " must be 0-" + MAX_PERCENT + "%");
    }

    public static String normalizeItemKey(String key) {
        String k = key.trim();
        if (!k.contains(":")) k = "minecraft:" + k;
        if (!ID.matcher(k).matches()) throw new IllegalArgumentException("Not an item id: " + key);
        return k;
    }

    public static String normalizeRateKey(String key) {
        String k = key.trim();
        if (k.startsWith("@")) {
            if (!NAMESPACE.matcher(k.substring(1)).matches()) throw new IllegalArgumentException("Not a mod id: " + key);
            return k;
        }
        if (k.equals("#food")) return k;
        if (k.startsWith("#")) return "#" + normalizeItemKey(k.substring(1));
        return normalizeItemKey(k);
    }

    /** The buyer pays {@code base}, the listed price. The tax is taken out of what the seller receives. */
    public record Quote(long base, int percent, long tax, long minimum) {
        public long net() {
            return base - tax;
        }

        public boolean belowMinimum() {
            return base < minimum;
        }
    }

    public int rateFor(String item, Set<String> tags) {
        Integer rate = match(rates, item, tags);
        return rate != null ? rate : defaultPercent;
    }

    /** Minimum price per single item; 0 if no rule matches. */
    public long minimumFor(String item, Set<String> tags) {
        Long minimum = match(minimums, item, tags);
        return minimum != null ? minimum : 0L;
    }

    private static <T extends Comparable<T>> T match(Map<String, T> rules, String item, Set<String> tags) {
        T exact = rules.get(item);
        if (exact != null) return exact;
        T best = null;
        for (String tag : tags) {
            T value = rules.get(tag);
            if (value != null && (best == null || value.compareTo(best) > 0)) best = value;
        }
        return best != null ? best : rules.get("@" + item.substring(0, item.indexOf(':')));
    }

    /**
     * @param base  price of one trade before tax
     * @param count number of items in one trade (minimum prices are per item)
     * @param exempt creative vendors: no tax and no minimum
     */
    public Quote quote(String item, Set<String> tags, long base, int count, boolean exempt) {
        if (base < 0 || base > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid price");
        if (exempt) return new Quote(base, 0, 0, 0);
        int percent = rateFor(item, tags);
        // Round up to a whole spur; never more than the price itself.
        long tax = Math.min(base, (base * percent + 99) / 100);
        long minimum = minimumFor(item, tags) * Math.max(1, count);
        return new Quote(base, percent, tax, minimum);
    }
}

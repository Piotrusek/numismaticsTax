package piotrusek.numismatics.taxation.pricing;

/** Splits spurs into whole cogs and the leftover spurs. */
public record CogAmount(long cogs, long spurs) {
    public static final int SPURS_PER_COG = 64;

    public static CogAmount of(long totalSpurs) {
        return new CogAmount(totalSpurs / SPURS_PER_COG, totalSpurs % SPURS_PER_COG);
    }
}

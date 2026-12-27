package piotrusek.numismatics.taxation;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import piotrusek.numismatics.taxation.pricing.CogAmount;

/** How every amount is shown to players: "2 cogs 15 spurs". */
public final class MoneyText {
    private MoneyText() {}

    public static MutableComponent of(long totalSpurs) {
        CogAmount amount = CogAmount.of(totalSpurs);
        if (amount.cogs() == 0) return spurs(amount.spurs());
        MutableComponent cogs = Component.translatable(
                amount.cogs() == 1 ? "numismaticstax.money.cog" : "numismaticstax.money.cogs", amount.cogs());
        return amount.spurs() == 0 ? cogs : cogs.append(" ").append(spurs(amount.spurs()));
    }

    private static MutableComponent spurs(long count) {
        return Component.translatable(
                count == 1 ? "numismaticstax.money.spur" : "numismaticstax.money.spurs", count);
    }
}

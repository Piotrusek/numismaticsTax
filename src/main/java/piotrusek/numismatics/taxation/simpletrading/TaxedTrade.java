package piotrusek.numismatics.taxation.simpletrading;

import piotrusek.numismatics.taxation.pricing.TradeSplit;

/** State added to Simple Trading's TradeSession. */
public interface TaxedTrade {
    TradeSplit.Payer numismaticstax$payer();

    void numismaticstax$setPayer(TradeSplit.Payer payer);

    /** Sets both players to Not Ready without any chat message. */
    void numismaticstax$resetReady();

    /** The tax is fixed when the trade opens, so players pay what the button showed. */
    long numismaticstax$tax();
}

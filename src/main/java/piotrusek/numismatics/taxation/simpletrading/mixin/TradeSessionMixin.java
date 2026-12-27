package piotrusek.numismatics.taxation.simpletrading.mixin;

import mc.simpletrading.economy.TradeGui;
import mc.simpletrading.economy.TradeSession;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import piotrusek.numismatics.taxation.TradeConfig;
import piotrusek.numismatics.taxation.pricing.TradeSplit;
import piotrusek.numismatics.taxation.simpletrading.SimpleTradingTax;
import piotrusek.numismatics.taxation.simpletrading.TaxedTrade;

@Mixin(value = TradeSession.class, remap = false)
public abstract class TradeSessionMixin implements TaxedTrade {
    @Shadow private boolean playerAReady;
    @Shadow private boolean playerBReady;
    @Shadow private boolean completed;

    @Unique private TradeSplit.Payer numismaticstax$payer = TradeSplit.Payer.EQUAL;
    @Unique private long numismaticstax$tax = -1;

    @Override
    public TradeSplit.Payer numismaticstax$payer() {
        return numismaticstax$payer;
    }

    @Override
    public void numismaticstax$setPayer(TradeSplit.Payer payer) {
        numismaticstax$payer = payer;
    }

    @Override
    public void numismaticstax$resetReady() {
        playerAReady = false;
        playerBReady = false;
        TradeSession self = (TradeSession) (Object) this;
        TradeGui.updateButton(self.getContainer(), true, false);
        TradeGui.updateButton(self.getContainer(), false, false);
    }

    @Override
    public long numismaticstax$tax() {
        if (numismaticstax$tax < 0) numismaticstax$tax = TradeConfig.totalSpurs();
        return numismaticstax$tax;
    }

    /** Refuse "ready" early if the player can't pay their share. */
    @Inject(method = "toggleReady", at = @At("HEAD"), cancellable = true)
    private void numismaticstax$checkFunds(ServerPlayer player, CallbackInfo ci) {
        TradeSession self = (TradeSession) (Object) this;
        boolean ready = player.equals(self.getPlayerA()) ? playerAReady : playerBReady;
        if (!completed && !ready && !SimpleTradingTax.canAfford(self, player)) ci.cancel();
    }

    /** Last check, right before items change hands. */
    @Inject(method = "checkAndExecuteTrade", at = @At("HEAD"), cancellable = true)
    private void numismaticstax$chargeTax(CallbackInfo ci) {
        if (!playerAReady || !playerBReady || completed) return;
        TradeSession self = (TradeSession) (Object) this;
        if (!SimpleTradingTax.charge(self)) {
            numismaticstax$resetReady();
            ci.cancel();
        }
    }
}

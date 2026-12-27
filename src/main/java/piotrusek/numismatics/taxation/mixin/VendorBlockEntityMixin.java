package piotrusek.numismatics.taxation.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ithundxr.createnumismatics.content.backend.IDeductable;
import dev.ithundxr.createnumismatics.content.backend.ReasonHolder;
import dev.ithundxr.createnumismatics.content.backend.behaviours.SliderStylePriceBehaviour;
import dev.ithundxr.createnumismatics.content.coins.DiscreteCoinBag;
import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import piotrusek.numismatics.taxation.ConfigStore;
import piotrusek.numismatics.taxation.VendorTax;
import piotrusek.numismatics.taxation.pricing.PriceRules;

@Mixin(value = VendorBlockEntity.class, remap = false)
public abstract class VendorBlockEntityMixin {
    @Shadow private SliderStylePriceBehaviour price;
    @Shadow @Final protected DiscreteCoinBag inventory;

    private VendorBlockEntity numismaticstax$self() {
        return (VendorBlockEntity) (Object) this;
    }

    @WrapOperation(method = "trySellTo", at = @At(value = "INVOKE", target =
            "Ldev/ithundxr/createnumismatics/content/backend/behaviours/SliderStylePriceBehaviour;deduct(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;ZLdev/ithundxr/createnumismatics/content/backend/ReasonHolder;I)I"))
    private int numismaticstax$taxSale(SliderStylePriceBehaviour behaviour, Player player, InteractionHand hand,
                                       boolean addToSource, ReasonHolder reason, int maxTrades,
                                       Operation<Integer> original) {
        if (numismaticstax$self().isCreativeVendor()) {
            return original.call(behaviour, player, hand, addToSource, reason, maxTrades);
        }
        return VendorTax.sell(numismaticstax$self(), player, hand, reason, maxTrades);
    }

    @WrapOperation(method = "tryBuyFrom", at = @At(value = "INVOKE", target =
            "Ldev/ithundxr/createnumismatics/content/backend/behaviours/SliderStylePriceBehaviour;deductFromSelf(ILdev/ithundxr/createnumismatics/content/backend/IDeductable;ZLdev/ithundxr/createnumismatics/content/backend/ReasonHolder;)I"))
    private int numismaticstax$taxPurchase(SliderStylePriceBehaviour behaviour, int maxTrades, IDeductable card,
                                           boolean simulate, ReasonHolder reason, Operation<Integer> original) {
        // Numismatics only calls this for non-creative vendors.
        return VendorTax.buy(numismaticstax$self(), behaviour, inventory, card, maxTrades, simulate, reason);
    }

    @WrapOperation(method = "tryBuyFrom", at = @At(value = "INVOKE", target =
            "Ldev/ithundxr/createnumismatics/content/backend/behaviours/SliderStylePriceBehaviour;pay(Lnet/minecraft/world/entity/player/Player;)V"))
    private void numismaticstax$payAfterTax(SliderStylePriceBehaviour behaviour, Player player,
                                            Operation<Void> original) {
        if (numismaticstax$self().isCreativeVendor()) {
            original.call(behaviour, player);
        } else {
            VendorTax.payPlayer(numismaticstax$self(), player);
        }
    }

    @Inject(method = "hasEnoughMoney", at = @At("HEAD"), cancellable = true)
    private void numismaticstax$checkOwnerFunds(CallbackInfoReturnable<Boolean> cir) {
        VendorBlockEntity self = numismaticstax$self();
        if (!self.isCreativeVendor() && !self.getFilterItem().isEmpty()) {
            cir.setReturnValue(VendorTax.buy(self, price, inventory, self.getDeductable(), 1, true,
                    new ReasonHolder()) > 0);
        }
    }

    /** Buy mode has its own message here; sell mode reports the minimum from VendorTax.sell. */
    @Inject(method = "tryTransaction", at = @At("HEAD"), cancellable = true)
    private void numismaticstax$enforceMinimum(Player player, InteractionHand hand, boolean bulk, CallbackInfo ci) {
        VendorBlockEntity self = numismaticstax$self();
        if (self.isCreativeVendor() || self.getMode() != VendorBlockEntity.Mode.BUY) return;
        PriceRules.Quote quote = VendorTax.quote(self, ConfigStore.rules());
        if (quote != null && quote.belowMinimum()) {
            player.displayClientMessage(
                    VendorTax.belowMinimumMessage(quote).copy().withStyle(ChatFormatting.DARK_RED), true);
            ci.cancel();
        }
    }
}

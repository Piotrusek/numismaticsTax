package piotrusek.numismatics.taxation.mixin.client;

import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import piotrusek.numismatics.taxation.MoneyText;
import piotrusek.numismatics.taxation.VendorTax;
import piotrusek.numismatics.taxation.client.ClientPayloads;
import piotrusek.numismatics.taxation.pricing.PriceRules;

/** Shows price before tax, tax and total when looking at a vendor. */
@Mixin(value = VendorBlockEntity.class, remap = false)
public abstract class VendorTooltipMixin {
    @Inject(method = "addToTooltip", at = @At("RETURN"))
    private void numismaticstax$addTax(List<Component> tooltip, boolean sneaking, CallbackInfoReturnable<Boolean> cir) {
        VendorBlockEntity self = (VendorBlockEntity) (Object) this;
        PriceRules rules = ClientPayloads.rules();
        if (!cir.getReturnValue() || rules == null || self.isCreativeVendor()) return;
        PriceRules.Quote quote = VendorTax.quote(self, rules);
        if (quote == null) return;

        boolean buying = self.getMode() == VendorBlockEntity.Mode.BUY;
        numismaticstax$line(tooltip, Component.translatable("numismaticstax.price.net", MoneyText.of(quote.base())),
                ChatFormatting.GRAY);
        numismaticstax$line(tooltip, Component.translatable("numismaticstax.price.tax", quote.percent(), MoneyText.of(quote.tax())),
                ChatFormatting.GRAY);
        numismaticstax$line(tooltip, Component.translatable(
                buying ? "numismaticstax.price.owner_pays" : "numismaticstax.price.gross", MoneyText.of(quote.total())),
                ChatFormatting.GOLD);
        if (buying) {
            numismaticstax$line(tooltip, Component.translatable("numismaticstax.price.you_receive", MoneyText.of(quote.base())),
                    ChatFormatting.GREEN);
        }
        if (quote.belowMinimum()) {
            numismaticstax$line(tooltip, VendorTax.belowMinimumMessage(quote), ChatFormatting.RED);
        }
    }

    private static void numismaticstax$line(List<Component> tooltip, Component text, ChatFormatting colour) {
        tooltip.add(Component.literal("    ").append(text.copy().withStyle(colour)));
    }
}

package piotrusek.numismatics.taxation.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import dev.ithundxr.createnumismatics.content.vendor.VendorMenu;
import dev.ithundxr.createnumismatics.content.vendor.VendorScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import piotrusek.numismatics.taxation.MoneyText;
import piotrusek.numismatics.taxation.VendorTax;
import piotrusek.numismatics.taxation.client.ClientPayloads;
import piotrusek.numismatics.taxation.pricing.PriceRules;

/** Replaces the price line in the vendor's middle window with price, tax and what the seller gets. */
@Mixin(value = VendorScreen.class, remap = false)
public abstract class VendorScreenMixin {
    /** Widest text that still fits inside the window. */
    @Unique private static final int numismaticstax$MAX_WIDTH = 232;

    // ordinal 0 draws the title, ordinal 1 draws the price
    @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void numismaticstax$priceWindow(GuiGraphics graphics, Font font, Component original, int x, int y,
                                            int colour, Operation<Void> call) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        VendorBlockEntity vendor = (VendorBlockEntity) ((VendorMenu) screen.getMenu()).contentHolder;
        PriceRules rules = ClientPayloads.rules();
        PriceRules.Quote quote = rules == null || vendor.isCreativeVendor() ? null : VendorTax.quote(vendor, rules);

        if (quote == null) { // creative vendor or no trade item: price only
            numismaticstax$line(graphics, font, Component.translatable("numismaticstax.price.listed",
                    MoneyText.of(vendor.getTotalPrice())), x, y, colour);
            return;
        }

        boolean buying = vendor.getMode() == VendorBlockEntity.Mode.BUY;
        numismaticstax$line(graphics, font, Component.translatable(
                buying ? "numismaticstax.price.owner_pays" : "numismaticstax.price.buyer_pays",
                MoneyText.of(quote.base())), x, y - 5, colour);

        if (quote.belowMinimum()) {
            numismaticstax$line(graphics, font, Component.translatable("numismaticstax.price.minimum",
                    MoneyText.of(quote.minimum())), x, y + 4, 0xFF5555);
        } else {
            numismaticstax$line(graphics, font, Component.translatable("numismaticstax.price.seller_line",
                    MoneyText.of(quote.net()), quote.percent(), MoneyText.of(quote.tax())), x, y + 4, 0xFFD040);
        }
    }

    @Unique
    private static void numismaticstax$line(GuiGraphics graphics, Font font, Component text, int centreX, int y,
                                            int colour) {
        float scale = Math.min(1F, numismaticstax$MAX_WIDTH / (float) Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(centreX, y, 0);
        graphics.pose().scale(scale, scale, 1F);
        graphics.drawCenteredString(font, text, 0, 0, colour);
        graphics.pose().popPose();
    }
}

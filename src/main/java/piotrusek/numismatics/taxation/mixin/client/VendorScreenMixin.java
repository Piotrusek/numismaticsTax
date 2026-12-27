package piotrusek.numismatics.taxation.mixin.client;

import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import dev.ithundxr.createnumismatics.content.vendor.VendorMenu;
import dev.ithundxr.createnumismatics.content.vendor.VendorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import piotrusek.numismatics.taxation.VendorTax;
import piotrusek.numismatics.taxation.client.ClientPayloads;
import piotrusek.numismatics.taxation.pricing.PriceRules;

/** While the owner sets a price (before tax), shows what the buyer will pay. */
@Mixin(value = VendorScreen.class, remap = false)
public abstract class VendorScreenMixin {
    @Inject(method = "renderBg", at = @At("TAIL"))
    private void numismaticstax$showTax(GuiGraphics graphics, float partialTick, int mouseX, int mouseY,
                                        CallbackInfo ci) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        VendorBlockEntity vendor = (VendorBlockEntity) ((VendorMenu) screen.getMenu()).contentHolder;
        PriceRules rules = ClientPayloads.rules();
        if (rules == null || vendor.isCreativeVendor()) return;
        PriceRules.Quote quote = VendorTax.quote(vendor, rules);
        if (quote == null) return;

        int x = screen.getGuiLeft() + screen.getXSize() + 4;
        int y = screen.getGuiTop() + 20;
        boolean buying = vendor.getMode() == VendorBlockEntity.Mode.BUY;
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, Component.translatable("numismaticstax.price.net", quote.base()), x, y, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("numismaticstax.price.tax", quote.percent(), quote.tax()),
                x, y + 11, 0xFFFFFF);
        graphics.drawString(font, Component.translatable(
                buying ? "numismaticstax.price.owner_pays" : "numismaticstax.price.gross", quote.total()),
                x, y + 22, 0xFFD040);
        if (quote.belowMinimum()) {
            graphics.drawString(font, Component.translatable("numismaticstax.price.minimum", quote.minimum()),
                    x, y + 36, 0xFF5555);
        }
    }
}

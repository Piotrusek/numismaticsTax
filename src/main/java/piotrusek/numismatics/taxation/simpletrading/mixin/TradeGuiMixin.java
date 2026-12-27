package piotrusek.numismatics.taxation.simpletrading.mixin;

import mc.simpletrading.economy.TradeGui;
import mc.simpletrading.economy.TradeMenuContainer;
import mc.simpletrading.economy.TradeSession;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import piotrusek.numismatics.taxation.simpletrading.SimpleTradingTax;

@Mixin(value = TradeGui.class, remap = false)
public abstract class TradeGuiMixin {
    @Inject(method = "populate", at = @At("TAIL"))
    private static void numismaticstax$addPayerButton(TradeMenuContainer container, CallbackInfo ci) {
        SimpleTradingTax.updatePayerButton(container.getSession());
    }

    @Inject(method = "onClick", at = @At("HEAD"), cancellable = true)
    private static void numismaticstax$clickPayerButton(ServerPlayer player, TradeMenuContainer container, int slotId,
                                                        ClickType clickType, CallbackInfoReturnable<Boolean> cir) {
        TradeSession session = container.getSession();
        if (session != null && SimpleTradingTax.click(player, session, slotId, clickType)) cir.setReturnValue(true);
    }
}

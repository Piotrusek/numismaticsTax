package piotrusek.numismatics.taxation.client;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import piotrusek.numismatics.taxation.ConfigStore;
import piotrusek.numismatics.taxation.net.Payloads;
import piotrusek.numismatics.taxation.numismaticsTax;
import piotrusek.numismatics.taxation.pricing.PriceRules;

@EventBusSubscriber(modid = numismaticsTax.MODID, value = Dist.CLIENT)
public final class ClientPayloads {
    private static PriceRules rules;

    private ClientPayloads() {}

    /** The server's rules, or null when not connected. For display only. */
    public static PriceRules rules() {
        return rules;
    }

    public static void sync(Payloads.SyncRules payload) {
        rules = ConfigStore.fromJson(payload.json());
    }

    public static void openEditor(Payloads.OpenEditor payload) {
        Minecraft.getInstance().setScreen(
                new TaxAdminScreen(ConfigStore.fromJson(payload.json()), payload.revision()));
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        rules = null;
    }
}

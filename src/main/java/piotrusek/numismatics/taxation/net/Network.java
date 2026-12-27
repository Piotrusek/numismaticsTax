package piotrusek.numismatics.taxation.net;

import java.io.IOException;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import piotrusek.numismatics.taxation.ConfigStore;
import piotrusek.numismatics.taxation.Permissions;
import piotrusek.numismatics.taxation.client.ClientPayloads;
import piotrusek.numismatics.taxation.numismaticsTax;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // The lambdas keep client classes from loading on a dedicated server.
        registrar.playToClient(Payloads.SyncRules.TYPE, Payloads.SyncRules.CODEC,
                (payload, context) -> ClientPayloads.sync(payload));
        registrar.playToClient(Payloads.OpenEditor.TYPE, Payloads.OpenEditor.CODEC,
                (payload, context) -> ClientPayloads.openEditor(payload));
        registrar.playToServer(Payloads.SaveRules.TYPE, Payloads.SaveRules.CODEC, Network::save);
    }

    public static void syncRules(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new Payloads.SyncRules(ConfigStore.toJson(ConfigStore.rules())));
    }

    public static void syncAll() {
        PacketDistributor.sendToAllPlayers(new Payloads.SyncRules(ConfigStore.toJson(ConfigStore.rules())));
    }

    public static void openEditor(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new Payloads.OpenEditor(
                ConfigStore.toJson(ConfigStore.rules()), ConfigStore.revision()));
    }

    private static void save(Payloads.SaveRules payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        // Never trust the client: check the permission again here.
        if (!Permissions.has(player, Permissions.ADMIN)) {
            player.sendSystemMessage(Component.translatable("numismaticstax.no_permission"));
            return;
        }
        if (payload.revision() != ConfigStore.revision()) {
            player.sendSystemMessage(Component.translatable("numismaticstax.save.stale"));
            return;
        }
        try {
            ConfigStore.save(ConfigStore.fromJson(payload.json()));
        } catch (IOException | RuntimeException e) {
            numismaticsTax.LOGGER.error("Rejected tax rules from {}", player.getGameProfile().getName(), e);
            player.sendSystemMessage(Component.translatable("numismaticstax.save.failed"));
            return;
        }
        numismaticsTax.LOGGER.info("{} updated the tax rules", player.getGameProfile().getName());
        player.sendSystemMessage(Component.translatable("numismaticstax.save.ok"));
        syncAll();
    }
}

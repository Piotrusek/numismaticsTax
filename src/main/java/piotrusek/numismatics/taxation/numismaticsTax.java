package piotrusek.numismatics.taxation;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import org.slf4j.Logger;
import piotrusek.numismatics.taxation.net.Network;

@Mod(numismaticsTax.MODID)
public class numismaticsTax {
    public static final String MODID = "numismaticstax";
    public static final Logger LOGGER = LogUtils.getLogger();

    public numismaticsTax(IEventBus modEventBus) {
        modEventBus.addListener(Network::register);

        NeoForge.EVENT_BUS.addListener((PermissionGatherEvent.Nodes event) -> Permissions.register(event));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> TaxCommands.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> {
            ConfigStore.load();
            TradeConfig.load();
        });
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> Treasury.onServerStarted(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (event.getServer().getTickCount() % 100 == 0) Treasury.syncAccess(event.getServer());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Network.syncRules(player);
                Treasury.syncAccess(player.server);
            }
        });
    }
}

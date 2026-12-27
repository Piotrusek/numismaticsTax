package piotrusek.numismatics.taxation;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

/** NeoForge permission nodes; LuckPerms plugs into these. Without it, operators (level 2+) have them. */
public final class Permissions {
    public static final PermissionNode<Boolean> ADMIN = node("admin");
    public static final PermissionNode<Boolean> TREASURY_VIEW = node("treasury.view");
    public static final PermissionNode<Boolean> TREASURY_WITHDRAW = node("treasury.withdraw");
    public static final PermissionNode<Boolean> TREASURY_CARD = node("treasury.card");

    private Permissions() {}

    private static PermissionNode<Boolean> node(String name) {
        return new PermissionNode<>(numismaticsTax.MODID, name, PermissionTypes.BOOLEAN,
                (player, uuid, context) -> player != null && player.hasPermissions(2));
    }

    static void register(PermissionGatherEvent.Nodes event) {
        event.addNodes(ADMIN, TREASURY_VIEW, TREASURY_WITHDRAW, TREASURY_CARD);
    }

    public static boolean has(ServerPlayer player, PermissionNode<Boolean> node) {
        return PermissionAPI.getPermission(player, node);
    }

    public static boolean has(CommandSourceStack source, PermissionNode<Boolean> node) {
        ServerPlayer player = source.getPlayer();
        return player != null ? has(player, node) : source.hasPermission(2);
    }
}

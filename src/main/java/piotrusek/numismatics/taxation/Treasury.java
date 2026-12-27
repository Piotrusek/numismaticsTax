package piotrusek.numismatics.taxation;

import dev.ithundxr.createnumismatics.Numismatics;
import dev.ithundxr.createnumismatics.content.backend.BankAccount;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The server's tax money: an ordinary Numismatics shared account (the Blaze Banker kind), saved with
 * the world. Its trust list is kept equal to the online players holding treasury.card, so a treasury
 * card stops working as soon as the permission is removed.
 */
public final class Treasury {
    public static final UUID ID = UUID.nameUUIDFromBytes("numismaticstax:treasury".getBytes(StandardCharsets.UTF_8));

    private static Set<UUID> trusted;

    private Treasury() {}

    public static BankAccount account() {
        BankAccount account = Numismatics.BANK.getOrCreateAccount(ID, BankAccount.Type.BLAZE_BANKER);
        if (account.getLabel() == null) account.setLabel("Server Treasury");
        return account;
    }

    static void onServerStarted(MinecraftServer server) {
        trusted = null; // forces the saved trust list to be rewritten
        syncAccess(server);
    }

    public static void syncAccess(MinecraftServer server) {
        Set<UUID> allowed = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (Permissions.has(player, Permissions.TREASURY_CARD)) allowed.add(player.getUUID());
        }
        if (allowed.equals(trusted)) return;
        account().updateTrustList(list -> {
            list.clear();
            list.addAll(allowed);
        });
        trusted = allowed;
    }

    public static void collect(long tax) {
        BankAccount account = account();
        while (tax > 0) {
            int part = (int) Math.min(tax, Integer.MAX_VALUE / 2);
            account.deposit(part);
            tax -= part;
        }
    }
}

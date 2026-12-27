package piotrusek.numismatics.taxation.simpletrading;

import dev.ithundxr.createnumismatics.Numismatics;
import dev.ithundxr.createnumismatics.content.backend.BankAccount;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.coins.CoinItem;
import dev.ithundxr.createnumismatics.util.ItemUtil;
import java.util.ArrayList;
import java.util.List;
import mc.simpletrading.economy.TradeMenuContainer;
import mc.simpletrading.economy.TradeSession;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import piotrusek.numismatics.taxation.MoneyText;
import piotrusek.numismatics.taxation.Treasury;
import piotrusek.numismatics.taxation.pricing.TradeSplit;
import piotrusek.numismatics.taxation.pricing.TradeSplit.Payer;

/** Only loaded when Simple Trading is installed. */
public final class SimpleTradingTax {
    /** Middle column, below the two ready buttons (slots 22 and 31). */
    public static final int PAYER_SLOT = 40;

    private SimpleTradingTax() {}

    private static TaxedTrade state(TradeSession session) {
        return (TaxedTrade) session;
    }

    private static long share(TradeSession session, boolean playerA) {
        TaxedTrade state = state(session);
        return TradeSplit.shares(state.numismaticstax$tax(), state.numismaticstax$payer())[playerA ? 0 : 1];
    }

    private static Component payerName(TradeSession session) {
        return switch (state(session).numismaticstax$payer()) {
            case EQUAL -> Component.translatable("numismaticstax.trade.equal");
            case A -> Component.translatable("numismaticstax.trade.pays_all",
                    session.getPlayerA().getName().getString());
            case B -> Component.translatable("numismaticstax.trade.pays_all",
                    session.getPlayerB().getName().getString());
        };
    }

    public static void updatePayerButton(TradeSession session) {
        TaxedTrade state = state(session);
        if (state.numismaticstax$tax() <= 0) return;

        ItemStack button = new ItemStack(Items.GOLD_NUGGET);
        button.set(DataComponents.CUSTOM_NAME, payerName(session).copy().withStyle(ChatFormatting.GOLD));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.translatable("numismaticstax.trade.total", MoneyText.of(state.numismaticstax$tax()))
                .withStyle(ChatFormatting.GRAY));
        lore.add(Component.translatable("numismaticstax.trade.share",
                session.getPlayerA().getName().getString(), MoneyText.of(share(session, true))).withStyle(ChatFormatting.GRAY));
        lore.add(Component.translatable("numismaticstax.trade.share",
                session.getPlayerB().getName().getString(), MoneyText.of(share(session, false))).withStyle(ChatFormatting.GRAY));
        lore.add(Component.translatable("numismaticstax.trade.click").withStyle(ChatFormatting.YELLOW));
        button.set(DataComponents.LORE, new ItemLore(lore));

        TradeMenuContainer container = session.getContainer();
        container.setUpdatingButtons(true); // don't count the button itself as a trade change
        container.setItem(PAYER_SLOT, button);
        container.setUpdatingButtons(false);
    }

    /** Returns true if the click was on our button and must be cancelled. */
    public static boolean click(ServerPlayer player, TradeSession session, int slot, ClickType type) {
        if (slot != PAYER_SLOT || state(session).numismaticstax$tax() <= 0) return false;
        if (type != ClickType.PICKUP) return true;

        boolean isA = player.equals(session.getPlayerA());
        Payer me = isA ? Payer.A : Payer.B;
        Payer other = isA ? Payer.B : Payer.A;
        Payer current = state(session).numismaticstax$payer();
        // From the clicking player's point of view: equal -> I pay -> you pay -> equal
        Payer next = current == Payer.EQUAL ? me : current == me ? other : Payer.EQUAL;
        state(session).numismaticstax$setPayer(next);

        session.onContainerChanged(); // Simple Trading resets both ready states
        updatePayerButton(session);
        Component notice = Component.translatable("numismaticstax.trade.changed",
                player.getName().getString(), payerName(session)).withStyle(ChatFormatting.GOLD);
        session.getPlayerA().sendSystemMessage(notice);
        session.getPlayerB().sendSystemMessage(notice);
        return true;
    }

    private static int[] coinValues() {
        Coin[] coins = Coin.values();
        int[] values = new int[coins.length];
        for (int i = 0; i < coins.length; i++) values[i] = coins[i].value;
        return values;
    }

    private static BankAccount bank(ServerPlayer player) {
        return Numismatics.BANK.getOrCreateAccount(player.getUUID(), BankAccount.Type.PLAYER);
    }

    private static TradeSplit.Charge plan(ServerPlayer player, long owed) {
        int[] held = new int[Coin.values().length];
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof CoinItem coin) held[coin.coin.ordinal()] += stack.getCount();
        }
        return TradeSplit.plan(owed, coinValues(), held, bank(player).getBalance());
    }

    /** False (with a message) if this player can't pay their current share. */
    public static boolean canAfford(TradeSession session, ServerPlayer player) {
        long owed = share(session, player.equals(session.getPlayerA()));
        if (plan(player, owed) != null) return true;
        player.sendSystemMessage(Component.translatable("numismaticstax.trade.cannot_pay", MoneyText.of(owed))
                .withStyle(ChatFormatting.RED));
        return false;
    }

    /** Takes both shares, or nothing at all. */
    public static boolean charge(TradeSession session) {
        ServerPlayer a = session.getPlayerA();
        ServerPlayer b = session.getPlayerB();
        long owedA = share(session, true);
        long owedB = share(session, false);
        TradeSplit.Charge chargeA = plan(a, owedA);
        TradeSplit.Charge chargeB = plan(b, owedB);
        if (chargeA == null || chargeB == null) {
            String name = (chargeA == null ? a : b).getName().getString();
            Component notice = Component.translatable("numismaticstax.trade.blocked", name)
                    .withStyle(ChatFormatting.RED);
            a.sendSystemMessage(notice);
            b.sendSystemMessage(notice);
            return false;
        }
        apply(a, owedA, chargeA);
        apply(b, owedB, chargeB);
        return true;
    }

    private static void apply(ServerPlayer player, long owed, TradeSplit.Charge charge) {
        if (owed <= 0) return;
        if (charge.bank() > 0) bank(player).deduct((int) charge.bank(), false);

        int[] take = charge.coins().clone();
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof CoinItem coin) {
                int used = Math.min(take[coin.coin.ordinal()], stack.getCount());
                take[coin.coin.ordinal()] -= used;
                stack.shrink(used);
            }
        }
        long change = charge.change();
        for (Coin coin : Coin.valuesHighToLow()) {
            long count = change / coin.value;
            change %= coin.value;
            while (count > 0) {
                int part = (int) Math.min(count, 64);
                ItemUtil.givePlayerItem(player, coin.asStack(part));
                count -= part;
            }
        }
        Treasury.collect(owed);
        player.sendSystemMessage(Component.translatable("numismaticstax.trade.paid", MoneyText.of(owed))
                .withStyle(ChatFormatting.GRAY));
    }
}

package piotrusek.numismatics.taxation;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.ithundxr.createnumismatics.Numismatics;
import dev.ithundxr.createnumismatics.content.backend.BankAccount;
import dev.ithundxr.createnumismatics.content.bank.CardItem;
import dev.ithundxr.createnumismatics.util.ItemUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import piotrusek.numismatics.taxation.net.Network;

public final class TaxCommands {
    private TaxCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("numismaticstax")
                .then(Commands.literal("admin")
                        .requires(s -> Permissions.has(s, Permissions.ADMIN))
                        .executes(c -> {
                            Network.openEditor(c.getSource().getPlayerOrException());
                            return 1;
                        }))
                .then(Commands.literal("reload")
                        .requires(s -> Permissions.has(s, Permissions.ADMIN))
                        .executes(c -> {
                            if (!ConfigStore.load() | !TradeConfig.load()) {
                                c.getSource().sendFailure(Component.translatable("numismaticstax.reload.failed"));
                                return 0;
                            }
                            Network.syncAll();
                            c.getSource().sendSuccess(() -> Component.translatable("numismaticstax.reload.ok"), true);
                            return 1;
                        }))
                .then(Commands.literal("treasury")
                        .requires(s -> Permissions.has(s, Permissions.TREASURY_VIEW)
                                || Permissions.has(s, Permissions.TREASURY_WITHDRAW))
                        .executes(c -> balance(c.getSource()))
                        .then(Commands.literal("withdraw")
                                .requires(s -> Permissions.has(s, Permissions.TREASURY_WITHDRAW))
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(c -> withdraw(c.getSource(),
                                                IntegerArgumentType.getInteger(c, "amount"))))))
                .then(Commands.literal("card")
                        .requires(s -> Permissions.has(s, Permissions.TREASURY_CARD))
                        .executes(c -> card(c.getSource()))));
    }

    private static int balance(CommandSourceStack source) {
        if (!Permissions.has(source, Permissions.TREASURY_VIEW)) {
            source.sendFailure(Component.translatable("numismaticstax.no_permission"));
            return 0;
        }
        int balance = Treasury.account().getBalance();
        source.sendSuccess(() -> Component.translatable("numismaticstax.treasury.balance", MoneyText.of(balance)), false);
        return balance;
    }

    private static int withdraw(CommandSourceStack source, int amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BankAccount treasury = Treasury.account();
        BankAccount own = Numismatics.BANK.getOrCreateAccount(player.getUUID(), BankAccount.Type.PLAYER);
        if (!treasury.deduct(amount, false)) {
            source.sendFailure(Component.translatable("numismaticstax.treasury.insufficient", MoneyText.of(treasury.getBalance())));
            return 0;
        }
        own.deposit(amount);
        numismaticsTax.LOGGER.info("{} ({}) withdrew {} spurs from the treasury",
                player.getGameProfile().getName(), player.getUUID(), amount);
        source.sendSuccess(() -> Component.translatable("numismaticstax.treasury.withdrawn", MoneyText.of(amount)), true);
        return amount;
    }

    private static int card(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Treasury.account();
        Treasury.syncAccess(player.server);
        ItemStack card = new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("numismatics", "yellow_card")));
        CardItem.set(card, Treasury.ID);
        card.set(DataComponents.CUSTOM_NAME, Component.translatable("numismaticstax.card.name"));
        ItemUtil.givePlayerItem(player, card);
        numismaticsTax.LOGGER.info("{} ({}) received a treasury card",
                player.getGameProfile().getName(), player.getUUID());
        source.sendSuccess(() -> Component.translatable("numismaticstax.card.given"), true);
        return 1;
    }
}

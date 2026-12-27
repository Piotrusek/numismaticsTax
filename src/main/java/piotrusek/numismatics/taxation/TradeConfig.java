package piotrusek.numismatics.taxation;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/** Tax on Simple Trading trades: config/numismaticstax/trading.json. */
public final class TradeConfig {
    private static long totalSpurs = 2L * Coin.COG.value;

    private TradeConfig() {}

    /** Total tax per completed trade, both players together. 0 turns it off. */
    public static long totalSpurs() {
        return totalSpurs;
    }

    /** Returns false (keeping the old value) if the file is invalid. */
    public static boolean load() {
        if (!ModList.get().isLoaded("simpletrading")) return true;
        Path file = FMLPaths.CONFIGDIR.get().resolve("numismaticstax").resolve("trading.json");
        try {
            if (!Files.exists(file)) {
                JsonObject defaults = new JsonObject();
                defaults.addProperty("tradeTaxAmount", 2);
                defaults.addProperty("tradeTaxCoin", "cog");
                Files.createDirectories(file.getParent());
                Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(defaults),
                        StandardCharsets.UTF_8);
            }
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            long amount = root.get("tradeTaxAmount").getAsBigDecimal().longValueExact();
            Coin coin = Coin.getCoinFromName(root.get("tradeTaxCoin").getAsString());
            if (coin == null || amount < 0 || amount > 1_000_000_000L / coin.value) {
                throw new IllegalArgumentException("Invalid trade tax: " + root);
            }
            totalSpurs = amount * coin.value;
            return true;
        } catch (IOException | RuntimeException e) {
            numismaticsTax.LOGGER.error("Could not load {}; keeping the previous trade tax", file, e);
            return false;
        }
    }
}

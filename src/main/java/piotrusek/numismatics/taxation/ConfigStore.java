package piotrusek.numismatics.taxation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.fml.loading.FMLPaths;
import piotrusek.numismatics.taxation.pricing.PriceRules;

/** Server-side rules, stored in config/numismaticstax/pricing.json. */
public final class ConfigStore {
    /** Change this if you want the files somewhere else (relative to the config folder). */
    private static final String FOLDER = "numismaticstax";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static PriceRules rules = PriceRules.initial();
    private static int revision;

    private ConfigStore() {}

    public static PriceRules rules() {
        return rules;
    }

    public static int revision() {
        return revision;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(FOLDER).resolve("pricing.json");
    }

    /** A broken file is never overwritten here: the previous rules stay active and the error is logged. */
    public static boolean load() {
        Path file = file();
        try {
            if (Files.exists(file)) {
                rules = fromJson(Files.readString(file, StandardCharsets.UTF_8));
            } else {
                rules = PriceRules.initial();
                write(rules);
            }
            revision++;
            return true;
        } catch (IOException | RuntimeException e) {
            numismaticsTax.LOGGER.error("Could not load {}; keeping the previous tax rules", file, e);
            return false;
        }
    }

    public static void save(PriceRules updated) throws IOException {
        write(updated);
        rules = updated;
        revision++;
    }

    private static void write(PriceRules value) throws IOException {
        Path file = file();
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) {
            Files.copy(file, file.resolveSibling("pricing.json.bak"), StandardCopyOption.REPLACE_EXISTING);
        }
        Path temp = file.resolveSibling("pricing.json.tmp");
        Files.writeString(temp, GSON.toJson(toTree(value)), StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private static JsonObject toTree(PriceRules value) {
        JsonObject root = new JsonObject();
        root.addProperty("defaultTaxPercent", value.defaultPercent());
        root.add("taxRates", GSON.toJsonTree(value.rates()));
        root.add("minimumPrices", GSON.toJsonTree(value.minimums()));
        return root;
    }

    /** Compact form used for network packets. */
    public static String toJson(PriceRules value) {
        return new Gson().toJson(toTree(value));
    }

    public static PriceRules fromJson(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<String, Integer> rates = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("taxRates").entrySet()) {
            rates.put(e.getKey(), whole(e.getValue()).intValueExact());
        }
        Map<String, Long> minimums = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("minimumPrices").entrySet()) {
            minimums.put(e.getKey(), whole(e.getValue()).longValueExact());
        }
        return new PriceRules(whole(root.get("defaultTaxPercent")).intValueExact(), rates, minimums);
    }

    private static BigDecimal whole(JsonElement element) {
        return element.getAsBigDecimal();
    }
}

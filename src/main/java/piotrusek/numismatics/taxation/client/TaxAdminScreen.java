package piotrusek.numismatics.taxation.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import piotrusek.numismatics.taxation.ConfigStore;
import piotrusek.numismatics.taxation.MoneyText;
import piotrusek.numismatics.taxation.net.Payloads;
import piotrusek.numismatics.taxation.pricing.PriceRules;

/** Editor for /numismaticstax admin. Nothing changes on the server until "Save". */
public class TaxAdminScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int ROW = 20;
    private static final int TOP = 62;

    private final int revision;
    private final Map<String, Integer> rates;
    private final Map<String, Long> minimums;
    private String defaultPercent;
    private boolean minimumsTab;
    private int scroll;
    private String key = "";
    private String value = "";
    private Component error = Component.empty();
    private String completion = "";
    private EditBox keyBox;

    public TaxAdminScreen(PriceRules rules, int revision) {
        super(Component.translatable("numismaticstax.gui.title"));
        this.revision = revision;
        this.rates = new TreeMap<>(rules.rates());
        this.minimums = new TreeMap<>(rules.minimums());
        this.defaultPercent = Integer.toString(rules.defaultPercent());
    }

    private int visibleRows() {
        return Math.max(2, (height - TOP - 92) / ROW);
    }

    private List<String> keys() {
        return new ArrayList<>(minimumsTab ? minimums.keySet() : rates.keySet());
    }

    @Override
    protected void init() {
        int left = (width - WIDTH) / 2;

        Button taxTab = addRenderableWidget(Button.builder(Component.translatable("numismaticstax.gui.tab.tax"),
                b -> switchTab(false)).bounds(left, 22, 96, 18).build());
        Button minTab = addRenderableWidget(Button.builder(Component.translatable("numismaticstax.gui.tab.min"),
                b -> switchTab(true)).bounds(left + 100, 22, 96, 18).build());
        taxTab.active = minimumsTab;
        minTab.active = !minimumsTab;

        if (!minimumsTab) {
            EditBox defaults = new EditBox(font, left + WIDTH - 40, 23, 40, 16,
                    Component.translatable("numismaticstax.gui.default"));
            defaults.setMaxLength(5);
            defaults.setValue(defaultPercent);
            defaults.setResponder(text -> defaultPercent = text);
            addRenderableWidget(defaults);
        }

        List<String> keys = keys();
        scroll = Math.max(0, Math.min(scroll, keys.size() - visibleRows()));
        for (int i = 0; i < visibleRows() && scroll + i < keys.size(); i++) {
            String entry = keys.get(scroll + i);
            Component shown = minimumsTab ? MoneyText.of(minimums.get(entry)) : Component.literal(rates.get(entry) + "%");
            int y = TOP + i * ROW;
            addRenderableWidget(Button.builder(Component.literal(entry + "  =  ").append(shown), b -> {
                key = entry;
                value = Long.toString(minimumsTab ? minimums.get(entry) : rates.get(entry));
                rebuildWidgets();
            }).bounds(left, y, WIDTH - 22, 18).build());
            addRenderableWidget(Button.builder(Component.literal("X"), b -> {
                if (minimumsTab) minimums.remove(entry);
                else rates.remove(entry);
                rebuildWidgets();
            }).bounds(left + WIDTH - 20, y, 20, 18).build());
        }

        int editY = TOP + visibleRows() * ROW + 14;
        keyBox = new EditBox(font, left, editY, 190, 18, Component.translatable("numismaticstax.gui.key"));
        keyBox.setMaxLength(128);
        keyBox.setResponder(text -> {
            key = text;
            suggest(text);
        });
        keyBox.setValue(key);
        suggest(key);
        addRenderableWidget(keyBox);

        EditBox valueBox = new EditBox(font, left + 196, editY, 104, 18,
                Component.translatable("numismaticstax.gui.value"));
        valueBox.setMaxLength(10);
        valueBox.setValue(value);
        valueBox.setResponder(text -> value = text);
        addRenderableWidget(valueBox);

        addRenderableWidget(Button.builder(Component.translatable("numismaticstax.gui.add"), b -> apply())
                .bounds(left, editY + 22, 96, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("numismaticstax.gui.held"), b -> useHeld())
                .bounds(left + 102, editY + 22, 96, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("numismaticstax.gui.save"), b -> save())
                .bounds(left, editY + 46, 147, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + 153, editY + 46, 147, 20).build());
    }

    private void switchTab(boolean toMinimums) {
        minimumsTab = toMinimums;
        scroll = 0;
        key = "";
        value = "";
        error = Component.empty();
        rebuildWidgets();
    }

    private void suggest(String typed) {
        completion = "";
        if (!typed.isEmpty()) {
            Stream<String> options = BuiltInRegistries.ITEM.keySet().stream().map(Object::toString);
            if (!minimumsTab && typed.startsWith("@")) {
                options = BuiltInRegistries.ITEM.keySet().stream().map(id -> "@" + id.getNamespace());
            } else if (!minimumsTab && typed.startsWith("#")) {
                options = Stream.concat(Stream.of("#food"),
                        BuiltInRegistries.ITEM.getTagNames().map(tag -> "#" + tag.location()));
            }
            completion = options.filter(o -> o.startsWith(typed)).sorted().findFirst().orElse("");
        }
        keyBox.setSuggestion(completion.length() > typed.length() ? completion.substring(typed.length()) : null);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_TAB && keyBox.isFocused() && !completion.isEmpty()
                && !completion.equals(key)) {
            keyBox.setValue(completion);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void useHeld() {
        ItemStack held = minecraft.player.getMainHandItem();
        if (held.isEmpty()) {
            error = Component.translatable("numismaticstax.gui.error.empty_hand");
            return;
        }
        key = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        rebuildWidgets();
    }

    /** Adds or updates the entry in the edit boxes. */
    private boolean apply() {
        try {
            long number = Long.parseLong(value.trim());
            if (minimumsTab) {
                String item = PriceRules.normalizeItemKey(key);
                new PriceRules(0, Map.of(), Map.of(item, number));
                minimums.put(item, number);
            } else {
                String rateKey = PriceRules.normalizeRateKey(key);
                new PriceRules(Math.toIntExact(number), Map.of(), Map.of());
                rates.put(rateKey, (int) number);
            }
        } catch (IllegalArgumentException | ArithmeticException e) {
            error = Component.translatable("numismaticstax.gui.error.invalid");
            return false;
        }
        key = "";
        value = "";
        error = Component.empty();
        rebuildWidgets();
        return true;
    }

    private void save() {
        // Don't silently drop an entry that was typed but not added yet.
        if (!key.isBlank() && !value.isBlank() && !apply()) return;
        try {
            String json = ConfigStore.toJson(
                    new PriceRules(Integer.parseInt(defaultPercent.trim()), rates, minimums));
            if (json.length() > Payloads.MAX_SAVE_LENGTH) {
                error = Component.translatable("numismaticstax.gui.error.too_big");
                return;
            }
            PacketDistributor.sendToServer(new Payloads.SaveRules(json, revision));
            onClose();
        } catch (IllegalArgumentException e) {
            error = Component.translatable("numismaticstax.gui.error.invalid");
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), keys().size() - visibleRows()));
        if (next != scroll) {
            scroll = next;
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = (width - WIDTH) / 2;
        graphics.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        if (!minimumsTab) {
            Component label = Component.translatable("numismaticstax.gui.default");
            graphics.drawString(font, label, left + WIDTH - 44 - font.width(label), 27, 0xFFFFFF);
        }
        graphics.drawString(font, Component.translatable(
                minimumsTab ? "numismaticstax.gui.help.min" : "numismaticstax.gui.help.tax"), left, 48, 0xA0A0A0);
        graphics.drawString(font, error, left, TOP + visibleRows() * ROW + 3, 0xFF6060);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

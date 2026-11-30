package pl.slogerski.heartistica;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.List;

final class HeartisticaConfigScreen extends Screen {
    private final Screen parent;
    private final HeartisticaConfig config = HeartisticaClient.config();
    private final CatalogView catalog = new CatalogView(HeartisticaClient.catalog(), config);
    private static final int CONTENT_HEIGHT = 350, MOB_CONTENT_HEIGHT = 130, GALLERY_TOP = 270;
    private final List<Placement> contentWidgets = new ArrayList<>();
    private ButtonWidget resetButton, doneButton, eventButton, catalogButton;
    private int scroll, settingsScroll, contentOrigin, viewportBottom;
    private Page page = Page.SETTINGS;
    private String displayedLanguage;

    private enum Page {
        SETTINGS("heartistica.title"), CATALOG("heartistica.catalog"), MOBS("heartistica.mob_health");

        private final String title;

        Page(String title) { this.title = title; }
    }

    public HeartisticaConfigScreen(Screen parent) { super(HeartText.text("heartistica.title")); this.parent = parent; }

    @Override protected void init() {
        displayedLanguage = config.language;
        contentWidgets.clear();
        viewportBottom = Math.max(29, height - (page == Page.SETTINGS ? 60 : 36));
        catalog.release();
        int panelWidth = Math.min(310, width - 24), left = (width - panelWidth) / 2, half = (panelWidth - 6) / 2;
        if (page == Page.MOBS) {
            content(toggle(left, 0, "heartistica.mobs_singleplayer", config.showMobsInSingleplayer,
                    value -> config.showMobsInSingleplayer = value));
            content(toggle(left, 22, "heartistica.mobs_multiplayer", config.showMobsInMultiplayer,
                    value -> config.showMobsInMultiplayer = value));
            addSliders(left, 44, panelWidth, true);
            doneButton = addDrawableChild(buttonBuilder(HeartText.text("heartistica.back"), button -> close())
                    .dimensions(width / 2 - 75, height - 28, 150, 20).build());
            positionContent();
            return;
        }
        if (page == Page.CATALOG) {
            resetButton = addDrawableChild(buttonBuilder(HeartText.text("heartistica.catalog.restore"), button -> {
                CatalogService.restore(config); clearAndInit();
            }).dimensions(left, 30, half, 20).build());
            eventButton = addDrawableChild(buttonBuilder(HeartText.events(), button -> {
                HeartisticaClient.catalog().toggleEvents(config); clearAndInit();
            }).dimensions(left + half + 6, 30, half, 20).build());
            doneButton = addDrawableChild(buttonBuilder(HeartText.text("heartistica.back"), button -> {
                page = Page.SETTINGS; clearAndInit();
            }).dimensions(width / 2 - 75, height - 28, 150, 20).build());
            return;
        }
        content(toggle(left, 0, "heartistica.enabled", config.enabled, value -> config.enabled = value));
        eventButton = content(buttonBuilder(HeartText.events(), button -> {
            HeartisticaClient.catalog().toggleEvents(config); clearAndInit();
        }).dimensions(left, 22, panelWidth, 20).build());
        addSliders(left, 44, panelWidth, false);
        content(buttonBuilder(HeartText.text(config.numericDisplay ? "heartistica.display.numeric" : "heartistica.display.hearts"), button -> {
            config.numericDisplay = !config.numericDisplay; clearAndInit();
        }).dimensions(left, 132, panelWidth, 20).build());
        content(toggle(left, 154, "heartistica.only_absorption", config.onlyAbsorption, value -> config.onlyAbsorption = value));
        content(toggle(left, 176, "heartistica.only_when_damaged", config.onlyWhenDamaged, value -> config.onlyWhenDamaged = value));
        content(buttonBuilder(HeartText.text("heartistica.mob_health"), button -> {
            settingsScroll = scroll;
            scroll = 0;
            page = Page.MOBS;
            clearAndInit();
        }).dimensions(left, 198, panelWidth, 20).build());
        ButtonWidget save = content(buttonBuilder(HeartText.text("heartistica.save_server"), button -> {
            if (HeartisticaClient.profiles().saveForServer()) clearAndInit();
            else button.setMessage(HeartText.text("heartistica.save_failed"));
        }).dimensions(left, 220, half, 20).build());
        ButtonWidget restore = content(buttonBuilder(HeartText.text("heartistica.back_default"), button -> {
            if (HeartisticaClient.profiles().backToDefault()) clearAndInit();
            else button.setMessage(HeartText.text("heartistica.save_failed"));
        }).dimensions(left + half + 6, 220, half, 20).build());
        save.active = HeartisticaClient.profiles().canSave();
        restore.active = HeartisticaClient.profiles().canRestore();
        content(buttonBuilder(HeartText.language(), button -> {
            HeartisticaClient.changeLanguage(); clearAndInit();
        }).dimensions(left, 242, panelWidth, 20).build());
        catalogButton = addDrawableChild(buttonBuilder(HeartText.text("heartistica.catalog.open"), button -> {
            page = Page.CATALOG; clearAndInit();
        }).dimensions(left, height - 52, panelWidth, 20).build());
        resetButton = addDrawableChild(buttonBuilder(HeartText.text("heartistica.reset"), button -> {
            HeartisticaClient.resetConfig(); clearAndInit();
        }).dimensions(left, height - 28, half, 20).build());
        doneButton = addDrawableChild(buttonBuilder(HeartText.text("heartistica.done"), button -> close())
                .dimensions(left + half + 6, height - 28, half, 20).build());
        positionContent();
    }

    private void addSliders(int left, int top, int width, boolean mobs) {
        content(new IntSlider(left, top, width, "heartistica.range", mobs ? config.mobRange : config.range, 0, 128, true, value -> {
            if (mobs) config.mobRange = value;
            else config.range = value;
        }));
        content(new IntSlider(left, top + 22, width, mobs ? "heartistica.nearest_mobs" : "heartistica.nearest",
                mobs ? config.nearestMobs : config.nearestPlayers, 0, 64, true, value -> {
                    if (mobs) config.nearestMobs = value;
                    else config.nearestPlayers = value;
                }));
        content(new IntSlider(left, top + 44, width, "heartistica.scale", mobs ? config.mobScalePercent : config.scalePercent,
                50, 200, false, value -> {
                    if (mobs) config.mobScalePercent = value;
                    else config.scalePercent = value;
                }));
        double height = mobs ? config.mobHeightOffsetPixels : config.heightOffsetPixels;
        content(new IntSlider(left, top + 66, width, "heartistica.height", (int) Math.round(height * 2), -16, 16, false, value -> {
            if (mobs) config.mobHeightOffsetPixels = value / 2.0;
            else config.heightOffsetPixels = value / 2.0;
        }));
    }

    private <T extends ClickableWidget> T content(T widget) {
        contentWidgets.add(new Placement(widget, widget.y));
        return addDrawableChild(widget);
    }
    private void positionContent() {
        int contentHeight = page == Page.MOBS ? MOB_CONTENT_HEIGHT : CONTENT_HEIGHT;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - (viewportBottom - 28))));
        contentOrigin = 28 + Math.max(0, (viewportBottom - 28 - contentHeight) / 2) - scroll;
        for (Placement placement : contentWidgets) {
            placement.widget.y = contentOrigin + placement.y;
            placement.widget.visible = placement.widget.y >= 28 && placement.widget.y + 20 <= viewportBottom;
        }
    }
    @Override public boolean mouseScrolled(double x, double y, double vertical) {
        double horizontal = 0;
        if (page != Page.MOBS && catalog.scrolling(x, y, horizontal, vertical)) return true;
        if (page != Page.CATALOG) { scroll -= (int) Math.round(vertical * 24); positionContent(); }
        return true;
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (page == Page.MOBS) return super.mouseClicked(x, y, button);
        String before = config.heartStyle;
        boolean events = HeartisticaClient.catalog().eventsEnabled(config);
        boolean handled = catalog.click(x, y, button);
        if (handled && (!before.equals(config.heartStyle) || events != HeartisticaClient.catalog().eventsEnabled(config))) clearAndInit();
        return handled || super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return catalog.drag(x) || super.mouseDragged(x, y, button, dx, dy); }
    @Override public boolean mouseReleased(double x, double y, int button) { return catalog.release() || super.mouseReleased(x, y, button); }
    private record Placement(ClickableWidget widget, int y) {}
    private ButtonWidget toggle(int x, int y, String key, boolean initial, BoolSetter setter) {
        return buttonBuilder(HeartText.toggle(key, initial), button -> { setter.set(!initial); clearAndInit(); })
                .dimensions(x, y, Math.min(310, width - 24), 20).build();
    }
    @Override public void close() {
        if (page == Page.MOBS) {
            page = Page.SETTINGS;
            scroll = settingsScroll;
            clearAndInit();
            return;
        }
        HeartisticaClient.profiles().saveCurrent();
        if (client != null) client.setScreen(parent);
    }

    @Override public void render(MatrixStack context, int mouseX, int mouseY, float delta) {
        if (!config.language.equals(displayedLanguage)) clearAndInit();
        if (page != Page.MOBS) eventButton.setMessage(HeartText.events());
        DrawableHelper.fill(context, 0, 0, width, height, SettingsColors.MENU_BACKGROUND);
        HeartCatalogCanvas canvas = new HeartCatalogCanvas(context, client);
        if (page == Page.CATALOG) {
            int top = CatalogView.top(height);
            catalog.render(canvas, width, top + 2, top, viewportBottom, true);
            eventButton.render(context, mouseX, mouseY, delta);
        } else {
            canvas.clip(0, 28, width, viewportBottom);
            for (Placement placement : contentWidgets) placement.widget.render(context, mouseX, mouseY, delta);
            if (page == Page.SETTINGS) catalog.render(canvas, width, contentOrigin + GALLERY_TOP, 28, viewportBottom, false);
            canvas.unclip();
            if (page == Page.SETTINGS) catalogButton.render(context, mouseX, mouseY, delta);
        }
        if (page != Page.MOBS) resetButton.render(context, mouseX, mouseY, delta);
        doneButton.render(context, mouseX, mouseY, delta);
        DrawableHelper.drawCenteredText(context, textRenderer, HeartText.text(page.title), width / 2, 12, 0xFFFFFFFF);
    }
    @FunctionalInterface private interface BoolSetter { void set(boolean value); }
    @FunctionalInterface private interface IntSetter { void set(int value); }
    private static final class IntSlider extends SliderWidget {
        private final String key;
        private final int min, max;
        private final boolean zeroIsOff;
        private final IntSetter setter;
        IntSlider(int x, int y, int width, String key, int initial, int min, int max, boolean zeroIsOff, IntSetter setter) {
            super(x, y, width, 20, Text.empty(), (initial - min) / (double) (max - min));
            this.key = key; this.min = min; this.max = max; this.zeroIsOff = zeroIsOff; this.setter = setter; updateMessage();
        }
        private int current() { return min + (int) Math.round(value * (max - min)); }
        @Override protected void updateMessage() {
            int current = current();
            Object shown = zeroIsOff && current == 0 ? UiText.get(HeartisticaClient.config().language, "heartistica.off")
                    : "heartistica.height".equals(key) ? HeartisticaConfig.heightText(current / 2.0) : current;
            setMessage(HeartText.text(key, shown));
        }
        @Override protected void applyValue() { setter.set(current()); }
    }
    private static LegacyButtonBuilder buttonBuilder(Text text, ButtonWidget.PressAction action) { return new LegacyButtonBuilder(text, action); }
    private static final class LegacyButtonBuilder {
        private final Text text;
        private final ButtonWidget.PressAction action;
        private int x, y, width, height;
        LegacyButtonBuilder(Text text, ButtonWidget.PressAction action) { this.text = text; this.action = action; }
        LegacyButtonBuilder dimensions(int x, int y, int width, int height) {
            this.x = x; this.y = y; this.width = width; this.height = height; return this;
        }
        ButtonWidget build() { return new ButtonWidget(x, y, width, height, text, action); }
    }

}

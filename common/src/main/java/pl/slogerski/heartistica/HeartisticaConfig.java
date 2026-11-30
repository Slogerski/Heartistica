package pl.slogerski.heartistica;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;

public final class HeartisticaConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int CURRENT_VERSION = 6;
    private static final int DEFAULT_RANGE = 48;
    private static final int DEFAULT_SCALE = 100;
    private static final double DEFAULT_HEIGHT = 4;
    private static final System.Logger LOGGER = System.getLogger("Heartistica");

    public int configVersion = CURRENT_VERSION;
    public boolean enabled = true;
    public int range = DEFAULT_RANGE;
    public int nearestPlayers = 0;
    public int scalePercent = DEFAULT_SCALE;
    public double heightOffsetPixels = DEFAULT_HEIGHT;
    public boolean numericDisplay = false;
    public boolean onlyAbsorption = false;
    public boolean onlyWhenDamaged = true;
    public boolean showMobsInSingleplayer = true;
    public boolean showMobsInMultiplayer = false;
    public int mobRange = DEFAULT_RANGE;
    public int nearestMobs = 0;
    public int mobScalePercent = DEFAULT_SCALE;
    public double mobHeightOffsetPixels = DEFAULT_HEIGHT;
    public String heartStyle = "resource_pack";
    public enum EventHeartsMode { AUTO, ON, OFF }
    public EventHeartsMode eventHeartsMode = EventHeartsMode.AUTO;
    public String language = "en_us";

    static HeartisticaConfig load() {
        return load(configPath());
    }

    static HeartisticaConfig load(Path path) {
        try {
            if (!Files.isRegularFile(path)) return new HeartisticaConfig();
            return fromJson(readJson(path));
        } catch (UnsupportedVersion error) {
            LOGGER.log(System.Logger.Level.WARNING, "Settings use a newer version; using defaults for this session");
            return new HeartisticaConfig();
        } catch (IOException | RuntimeException error) {
            LOGGER.log(System.Logger.Level.WARNING, "Could not read Heartistica settings: " + path, error);
            return new HeartisticaConfig();
        }
    }

    public void save() {
        save(configPath());
    }

    private static JsonObject readJson(Path path) throws IOException {
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(65_537);
            if (bytes.length > 65_536) throw new IOException("Settings file is too large");
            return JsonParser.parseString(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static int storedVersion(JsonObject data) {
        if (!data.has("configVersion")) return 1;
        var version = data.get("configVersion").getAsBigDecimal();
        if (version.compareTo(java.math.BigDecimal.valueOf(CURRENT_VERSION)) > 0) throw new UnsupportedVersion();
        return version.intValueExact();
    }

    static HeartisticaConfig fromJson(JsonObject data) {
        int storedVersion = storedVersion(data);
        HeartisticaConfig loaded = GSON.fromJson(data, HeartisticaConfig.class);
        if (storedVersion < 2 && loaded.range == 15) loaded.range = 48;
        if (storedVersion < 5 && !data.has("eventHeartsMode")) {
            loaded.eventHeartsMode = legacyEventMode(data, storedVersion, loaded.heartStyle);
        }
        if (storedVersion < 6) {
            if (!data.has("mobRange")) loaded.mobRange = loaded.range;
            if (!data.has("mobScalePercent")) loaded.mobScalePercent = loaded.scalePercent;
            if (!data.has("mobHeightOffsetPixels")) loaded.mobHeightOffsetPixels = loaded.heightOffsetPixels;
        }
        loaded.sanitize();
        return loaded;
    }

    private static EventHeartsMode legacyEventMode(JsonObject data, int version, String style) {
        boolean custom = !"resource_pack".equals(style);
        String key = custom && version >= 4 ? "catalogEventHearts" : "eventHearts";
        if (data.has(key)) {
            if (data.get(key).getAsBoolean() && custom) return EventHeartsMode.ON;
            if (!data.get(key).getAsBoolean() && (!custom || version < 4)) return EventHeartsMode.OFF;
        }
        if (!custom && data.has("resourcePackEventHearts") && data.get("resourcePackEventHearts").getAsBoolean())
            return EventHeartsMode.ON;
        return EventHeartsMode.AUTO;
    }

    boolean eventHeartsEnabled(boolean modifiedResourcePack) {
        return switch (eventHeartsMode) {
            case AUTO -> heartStyle.equals("resource_pack") && !modifiedResourcePack;
            case ON -> true;
            case OFF -> false;
        };
    }
    void setEventHearts(boolean enabled) {
        eventHeartsMode = enabled ? EventHeartsMode.ON : EventHeartsMode.OFF;
    }

    void save(Path path) {
        sanitize();
        Path temporary = null;
        try {
            path = path.toAbsolutePath();
            if (Files.isRegularFile(path)) {
                try { storedVersion(readJson(path)); }
                catch (UnsupportedVersion error) { throw error; }
                catch (RuntimeException ignored) {}
            }
            Files.createDirectories(path.getParent());
            temporary = Files.createTempFile(path.getParent(), "heartistica-", ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(this, writer);
            }
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (UnsupportedVersion error) {
            LOGGER.log(System.Logger.Level.WARNING, "Settings use a newer version; file left unchanged");
        } catch (IOException | RuntimeException error) {
            LOGGER.log(System.Logger.Level.WARNING, "Could not save Heartistica settings: " + path, error);
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); }
                catch (IOException | RuntimeException error) { LOGGER.log(System.Logger.Level.WARNING, "Could not remove temporary settings file", error); }
            }
        }
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("heartistica.json");
    }

    boolean shouldDisplayHealth(float health, float maxHealth, float absorption) {
        return HeartVisibilityRules.matches(health, maxHealth, absorption, numericDisplay,
                onlyAbsorption, onlyWhenDamaged);
    }

    boolean showMobs(boolean singleplayer) {
        return enabled && !onlyAbsorption && (singleplayer ? showMobsInSingleplayer : showMobsInMultiplayer);
    }

    double rangeSquared() {
        return squareRange(range);
    }

    double mobRangeSquared() {
        return squareRange(mobRange);
    }

    private static double squareRange(int range) {
        return range == 0 ? Double.POSITIVE_INFINITY : (double) range * range;
    }

    double heightAboveHead() {
        return heightAboveHead(heightOffsetPixels);
    }

    double mobHeightAboveHead() {
        return heightAboveHead(mobHeightOffsetPixels);
    }

    private static double heightAboveHead(double offset) {
        return 0.62 + (offset + 2) / 16.0;
    }

    public void reset() {
        configVersion = CURRENT_VERSION;
        heartStyle = "resource_pack";
        eventHeartsMode = EventHeartsMode.AUTO;
        language = "en_us";
        enabled = true;
        range = DEFAULT_RANGE;
        nearestPlayers = 0;
        scalePercent = DEFAULT_SCALE;
        heightOffsetPixels = DEFAULT_HEIGHT;
        numericDisplay = false;
        onlyAbsorption = false;
        onlyWhenDamaged = true;
        showMobsInSingleplayer = true;
        showMobsInMultiplayer = false;
        mobRange = DEFAULT_RANGE;
        nearestMobs = 0;
        mobScalePercent = DEFAULT_SCALE;
        mobHeightOffsetPixels = DEFAULT_HEIGHT;
    }

    HeartisticaConfig copy() {
        HeartisticaConfig copy = new HeartisticaConfig();
        copy.copyFrom(this);
        return copy;
    }

    void copyFrom(HeartisticaConfig source) {
        enabled = source.enabled;
        range = source.range;
        nearestPlayers = source.nearestPlayers;
        scalePercent = source.scalePercent;
        heightOffsetPixels = source.heightOffsetPixels;
        numericDisplay = source.numericDisplay;
        onlyAbsorption = source.onlyAbsorption;
        onlyWhenDamaged = source.onlyWhenDamaged;
        showMobsInSingleplayer = source.showMobsInSingleplayer;
        showMobsInMultiplayer = source.showMobsInMultiplayer;
        mobRange = source.mobRange;
        nearestMobs = source.nearestMobs;
        mobScalePercent = source.mobScalePercent;
        mobHeightOffsetPixels = source.mobHeightOffsetPixels;
        heartStyle = source.heartStyle;
        eventHeartsMode = source.eventHeartsMode;
        language = source.language;
        sanitize();
    }

    static String heightText(double height) {
        String value = java.math.BigDecimal.valueOf(height).stripTrailingZeros().toPlainString();
        return height > 0 ? "+" + value : value;
    }

    void sanitize() {
        if (heartStyle == null || !heartStyle.matches("[a-z0-9_-]+")) heartStyle = "resource_pack";
        if (!"pl_pl".equals(language)) language = "en_us";
        if (eventHeartsMode == null) eventHeartsMode = EventHeartsMode.AUTO;
        configVersion = CURRENT_VERSION;
        range = clamp(range, 0, 128);
        nearestPlayers = clamp(nearestPlayers, 0, 64);
        scalePercent = clamp(scalePercent, 50, 200);
        heightOffsetPixels = sanitizeHeight(heightOffsetPixels);
        mobRange = clamp(mobRange, 0, 128);
        nearestMobs = clamp(nearestMobs, 0, 64);
        mobScalePercent = clamp(mobScalePercent, 50, 200);
        mobHeightOffsetPixels = sanitizeHeight(mobHeightOffsetPixels);
    }

    private static double sanitizeHeight(double height) {
        return Double.isFinite(height) ? Math.round(Math.max(-8, Math.min(8, height)) * 2) / 2.0 : DEFAULT_HEIGHT;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static final class UnsupportedVersion extends RuntimeException {}
}

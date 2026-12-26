package com.swampwanderer.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Persistent client-side HUD layout (#38) and unified mod settings (#39).
 */
public final class ClientHudConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("SwampWandererHudConfig");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("swampwanderer_hud.json");

    public static final String W_PARTY = "party_hud";
    public static final String W_PROCS = "proc_bar";
    public static final String W_HINTS = "controls_hint";
    public static final String W_POSTURE = "posture_bar";
    public static final String W_DUMMY = "dummy_hud";

    public static final class WidgetLayout {
        public int xOff;
        public int yOff;
        public float scale;
        public boolean enabled;

        public WidgetLayout() {
            this(0, 0, 1.0f, true);
        }

        public WidgetLayout(int xOff, int yOff, float scale, boolean enabled) {
            this.xOff = xOff;
            this.yOff = yOff;
            this.scale = scale;
            this.enabled = enabled;
        }
    }

    // Unified client settings (#39)
    public boolean showDamageNumbers = true;
    public boolean showKeyHints = true;
    public boolean showProcBar = true;
    public boolean showPartyHud = true;
    public boolean partyHudCompact = false;
    public boolean screenFlashEnabled = true;
    public float combatAudioVolume = 1.0f;

    public Map<String, WidgetLayout> widgets = defaultWidgets();

    private static volatile ClientHudConfig INSTANCE;

    public static Map<String, WidgetLayout> defaultWidgets() {
        Map<String, WidgetLayout> map = new LinkedHashMap<>();
        map.put(W_PARTY, new WidgetLayout(8, 8, 1.0f, true));         // top-left anchor
        map.put(W_PROCS, new WidgetLayout(0, -68, 1.0f, true));       // bottom-center anchor
        map.put(W_HINTS, new WidgetLayout(0, 0, 1.0f, true));         // right after hotbar slot 9
        map.put(W_POSTURE, new WidgetLayout(0, 32, 1.0f, true));      // top-center anchor
        map.put(W_DUMMY, new WidgetLayout(-8, 8, 1.0f, true));        // top-right anchor
        return map;
    }

    public static ClientHudConfig get() {
        ClientHudConfig inst = INSTANCE;
        if (inst == null) {
            synchronized (ClientHudConfig.class) {
                inst = INSTANCE;
                if (inst == null) {
                    inst = loadInternal();
                    INSTANCE = inst;
                }
            }
        }
        return inst;
    }

    private static ClientHudConfig loadInternal() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
                ClientHudConfig loaded = GSON.fromJson(json, ClientHudConfig.class);
                if (loaded != null) {
                    if (loaded.widgets == null) {
                        loaded.widgets = defaultWidgets();
                    } else {
                        for (Map.Entry<String, WidgetLayout> def : defaultWidgets().entrySet()) {
                            loaded.widgets.putIfAbsent(def.getKey(), def.getValue());
                        }
                    }
                    loaded.combatAudioVolume = Math.max(0.0f, Math.min(1.5f, loaded.combatAudioVolume));
                    WidgetLayout hints = loaded.widgets.get(W_HINTS);
                    if (hints != null && hints.xOff == -8 && hints.yOff == -8) {
                        hints.xOff = 0;
                        hints.yOff = 0;
                        save(loaded);
                    }
                    return loaded;
                }
            }
        } catch (Exception e) {
            LOGGER.warn("[ClientHudConfig] Failed to load {}, using defaults", CONFIG_PATH, e);
        }
        ClientHudConfig def = new ClientHudConfig();
        save(def);
        return def;
    }

    public static void save() {
        save(get());
    }

    private static void save(ClientHudConfig cfg) {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(cfg), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("[ClientHudConfig] Failed to save {}", CONFIG_PATH, e);
        }
    }

    public void resetAll() {
        this.showDamageNumbers = true;
        this.showKeyHints = true;
        this.showProcBar = true;
        this.showPartyHud = true;
        this.partyHudCompact = false;
        this.screenFlashEnabled = true;
        this.combatAudioVolume = 1.0f;
        this.widgets = defaultWidgets();
        save(this);
    }

    public WidgetLayout layout(String widgetId) {
        return widgets.computeIfAbsent(widgetId, k -> defaultWidgets().getOrDefault(k, new WidgetLayout(8, 8, 1.0f, true)));
    }

    public int[] resolvePos(String widgetId, int sw, int sh, int boxW, int boxH) {
        WidgetLayout wl = layout(widgetId);
        int x;
        int y;
        switch (widgetId) {
            case W_PROCS -> {
                x = (sw - boxW) / 2 + wl.xOff;
                y = sh - boxH + wl.yOff;
            }
            case W_HINTS -> {
                x = sw / 2 + 95 + wl.xOff;
                y = sh - boxH - 2 + wl.yOff;
            }
            case W_POSTURE -> {
                x = (sw - boxW) / 2 + wl.xOff;
                y = wl.yOff;
            }
            case W_DUMMY -> {
                x = sw - boxW + wl.xOff;
                y = wl.yOff;
            }
            default -> {
                x = wl.xOff;
                y = wl.yOff;
            }
        }
        x = Math.max(2, Math.min(Math.max(2, sw - boxW - 2), x));
        y = Math.max(2, Math.min(Math.max(2, sh - boxH - 2), y));
        return new int[]{x, y};
    }

    public void setFromScreenPos(String widgetId, int screenX, int screenY, int sw, int sh, int boxW, int boxH) {
        WidgetLayout wl = layout(widgetId);
        int cx = Math.max(2, Math.min(Math.max(2, sw - boxW - 2), screenX));
        int cy = Math.max(2, Math.min(Math.max(2, sh - boxH - 2), screenY));
        switch (widgetId) {
            case W_PROCS -> {
                wl.xOff = cx - (sw - boxW) / 2;
                wl.yOff = cy - (sh - boxH);
            }
            case W_HINTS -> {
                wl.xOff = cx - (sw / 2 + 95);
                wl.yOff = cy - (sh - boxH - 2);
            }
            case W_POSTURE -> {
                wl.xOff = cx - (sw - boxW) / 2;
                wl.yOff = cy;
            }
            case W_DUMMY -> {
                wl.xOff = cx - (sw - boxW);
                wl.yOff = cy;
            }
            default -> {
                wl.xOff = cx;
                wl.yOff = cy;
            }
        }
    }
}

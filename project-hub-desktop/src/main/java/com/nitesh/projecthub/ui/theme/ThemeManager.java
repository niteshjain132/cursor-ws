package com.nitesh.projecthub.ui.theme;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

import javax.swing.UIManager;
import java.awt.Color;
import java.util.prefs.Preferences;

/**
 * Dark: FlatLaf IntelliJ Dark (Darcula).
 * Light: FlatLaf IntelliJ Light with refined slate/paper surfaces.
 */
public final class ThemeManager {

    public enum Mode { DARK, LIGHT }

    public static final Color ACCENT_DARK = new Color(0x3B82F6);
    public static final Color ACCENT_LIGHT = new Color(0x2563EB);

    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);
    private static final String KEY = "theme.mode";

    private ThemeManager() {}

    public static Mode current() {
        try {
            return Mode.valueOf(PREFS.get(KEY, Mode.DARK.name()));
        } catch (Exception e) {
            return Mode.DARK;
        }
    }

    public static Color accent() {
        return current() == Mode.DARK ? ACCENT_DARK : ACCENT_LIGHT;
    }

    public static void applySaved() {
        apply(current());
    }

    public static Mode toggle() {
        Mode next = current() == Mode.DARK ? Mode.LIGHT : Mode.DARK;
        apply(next);
        return next;
    }

    public static void apply(Mode mode) {
        PREFS.put(KEY, mode.name());
        try {
            if (mode == Mode.DARK) {
                UIManager.setLookAndFeel(new FlatDarculaLaf());
            } else {
                UIManager.setLookAndFeel(new FlatIntelliJLaf());
            }
        } catch (Exception e) {
            try {
                if (mode == Mode.DARK) FlatMacDarkLaf.setup();
                else FlatMacLightLaf.setup();
            } catch (Exception ignored) {
                FlatDarculaLaf.setup();
            }
        }
        polish(mode);
        FlatLaf.updateUI();
    }

    private static void polish(Mode mode) {
        boolean dark = mode == Mode.DARK;
        Color accent = dark ? ACCENT_DARK : ACCENT_LIGHT;

        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 9);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("List.rowHeight", 48);
        UIManager.put("Component.accentColor", accent);
        UIManager.put("Button.default.background", accent);
        UIManager.put("Button.default.foreground", Color.WHITE);
        UIManager.put("Button.default.hoverBackground", accent.brighter());
        UIManager.put("Button.default.pressedBackground", accent.darker());

        if (dark) {
            putHub(
                    new Color(0x14161B), // surface
                    new Color(0x1C1F26), // panel / sidebar
                    new Color(0x252932), // card
                    new Color(0x343A46), // border
                    new Color(0xF3F4F6), // text
                    new Color(0x9CA3AF), // muted
                    new Color(0x1E3A5F), // selection
                    accent
            );
        } else {
            // Paper / cool gray light — not washed-out white-on-white
            putHub(
                    new Color(0xE8ECF2), // surface
                    new Color(0xF7F8FA), // sidebar
                    new Color(0xFFFFFF), // card
                    new Color(0xD0D5DD), // border
                    new Color(0x111827), // text
                    new Color(0x6B7280), // muted
                    new Color(0xDBEAFE), // selection
                    accent
            );
        }
    }

    private static void putHub(Color surface, Color panel, Color card, Color border,
                               Color text, Color muted, Color selection, Color accent) {
        UIManager.put("Panel.background", surface);
        UIManager.put("Viewport.background", panel);
        UIManager.put("ScrollPane.background", panel);
        UIManager.put("ToolBar.background", panel);
        UIManager.put("List.background", panel);
        UIManager.put("List.foreground", text);
        UIManager.put("List.selectionBackground", selection);
        UIManager.put("List.selectionForeground", text);
        UIManager.put("TextArea.background", card);
        UIManager.put("TextArea.foreground", text);
        UIManager.put("TextField.background", card);
        UIManager.put("TextField.foreground", text);
        UIManager.put("Label.foreground", text);
        UIManager.put("ComboBox.background", card);

        UIManager.put("hub.surface", surface);
        UIManager.put("hub.panel", panel);
        UIManager.put("hub.card", card);
        UIManager.put("hub.border", border);
        UIManager.put("hub.muted", muted);
        UIManager.put("hub.text", text);
        UIManager.put("hub.selection", selection);
        UIManager.put("hub.accent", accent);
    }

    public static Color c(String key, Color fallback) {
        Object v = UIManager.get(key);
        return v instanceof Color color ? color : fallback;
    }
}

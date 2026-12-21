/*
 * GraphiumOS: the user's keyboard theme, layered over the stock light or dark theme.
 */
package com.android.inputmethod.latin.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.preference.PreferenceManager;

import com.android.inputmethod.keyboard.KeyboardTheme;
import com.android.inputmethod.keyboard.internal.KeyDrawParams;
import com.android.inputmethod.latin.R;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.EnumMap;

/**
 * One immutable-in-use snapshot of the settings. While {@link #isActive} is false nothing is
 * overridden and the keyboard looks exactly as the stock theme does.
 */
public final class CustomTheme {
    public static final String PREF_KEY = "pref_graphium_keyboard_theme";

    public enum Preset {
        DEFAULT("System"), GRAPHITE("Graphite"), AMOLED("AMOLED"), LIGHT("Light"),
        MIDNIGHT("Midnight"), FOREST("Forest"), ROSE("Rose"), OCEAN("Ocean"),
        MATERIAL_YOU("Material You");

        public final String label;
        Preset(final String label) { this.label = label; }
    }

    public enum Role {
        BACKGROUND("Background"), BACKGROUND_END("Gradient end"), KEY("Letter keys"),
        SPACEBAR("Space bar"), FUNCTIONAL("Function keys"), ENTER("Enter key"),
        TEXT("Letters"), FUNCTIONAL_TEXT("Function and enter icons"), HINT("Key hints"),
        SUGGESTION("Suggestions and toolbar"), ACCENT("Auto-correction word");

        public final String label;
        Role(final String label) { this.label = label; }
    }

    public enum Background {
        SOLID("Solid"), GRADIENT("Gradient"), IMAGE("Picture");

        public final String label;
        Background(final String label) { this.label = label; }
    }

    public enum Font {
        DEFAULT("Theme", null), SANS("Sans", "sans-serif"), MEDIUM("Medium", "sans-serif-medium"),
        LIGHT("Light", "sans-serif-light"), CONDENSED("Condensed", "sans-serif-condensed"),
        SERIF("Serif", "serif"), MONO("Mono", "monospace"), CASUAL("Casual", "casual"),
        CURSIVE("Cursive", "cursive");

        public final String label;
        final String mFamily;
        Font(final String label, final String family) {
            this.label = label;
            mFamily = family;
        }
    }

    /** A number setting with its range; {@link #get} returns the chosen value. */
    public enum Level {
        KEY_OPACITY("Key opacity (%)", 0, 100, 100),
        CORNER_RADIUS("Key corner radius (dp)", 0, 28, 9),
        KEY_GAP("Extra gap around keys (dp)", 0, 6, 0),
        BORDER("Key outline (dp)", 0, 3, 0),
        SHADOW("Key shadow (dp)", 0, 4, 0),
        TEXT_SIZE("Letter size (%)", 60, 140, 100),
        HINT_SIZE("Hint size (%)", 60, 160, 100),
        HEIGHT("Keyboard height (%)", 70, 130, 100),
        BOTTOM_PADDING("Space below keyboard (dp)", 0, 48, 0),
        IMAGE_DIM("Picture dimming (%)", 0, 80, 30),
        GRADIENT_ANGLE("Gradient direction (\u00b0)", 0, 315, 90);

        public final String label;
        public final int min, max, fallback;
        Level(final String label, final int min, final int max, final int fallback) {
            this.label = label;
            this.min = min;
            this.max = max;
            this.fallback = fallback;
        }
    }

    public enum Flag {
        SHOW_HINTS("Show key hints", true),
        BOLD("Bold letters", false),
        TEXT_SHADOW("Letter shadow", false),
        ROUND_ENTER("Round enter key", true);

        public final String label;
        public final boolean fallback;
        Flag(final String label, final boolean fallback) {
            this.label = label;
            this.fallback = fallback;
        }
    }

    public Preset preset = Preset.DEFAULT;
    public Background background = Background.SOLID;
    public Font font = Font.DEFAULT;
    /** Bumped when a new picture is chosen, so that the change is noticed. */
    public int imageVersion;
    public final EnumMap<Role, Integer> colors = new EnumMap<>(Role.class);
    private final EnumMap<Level, Integer> mLevels = new EnumMap<>(Level.class);
    private final EnumMap<Flag, Boolean> mFlags = new EnumMap<>(Flag.class);

    /** The resolved colors; see {@link #resolve}. */
    private final EnumMap<Role, Integer> mPalette = new EnumMap<>(Role.class);
    private String mRaw = "";
    private boolean mLxx;

    private static CustomTheme sCurrent = new CustomTheme();

    public static String raw(final Context context) {
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getString(PREF_KEY, "");
    }

    /** The saved theme with its colors resolved for [context]. */
    public static CustomTheme get(final Context context) {
        final String raw = raw(context);
        if (!raw.equals(sCurrent.mRaw)) {
            sCurrent = parse(raw);
        }
        sCurrent.resolve(context);
        return sCurrent;
    }

    /** The last loaded theme, for callers without a context. */
    public static CustomTheme current() {
        return sCurrent;
    }

    public boolean isActive() {
        return !mRaw.isEmpty();
    }

    /** Whether popups take their colors from this theme: a custom one, or light or dark. */
    public boolean themesPopups() {
        return isActive() || mLxx;
    }

    public int get(final Level level) {
        final Integer value = mLevels.get(level);
        return value == null ? level.fallback : Math.max(level.min, Math.min(level.max, value));
    }

    public void set(final Level level, final int value) {
        mLevels.put(level, value);
    }

    public boolean get(final Flag flag) {
        final Boolean value = mFlags.get(flag);
        return value == null ? flag.fallback : value;
    }

    public void set(final Flag flag, final boolean value) {
        mFlags.put(flag, value);
    }

    public int color(final Role role) {
        return mPalette.get(role);
    }

    public void save(final Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(PREF_KEY, toJson()).apply();
    }

    public String toJson() {
        final JSONObject o = new JSONObject();
        try {
            o.put("preset", preset.name());
            o.put("background", background.name());
            o.put("font", font.name());
            o.put("imageVersion", imageVersion);
            for (final Role role : colors.keySet()) o.put(role.name(), colors.get(role));
            for (final Level level : mLevels.keySet()) o.put(level.name(), mLevels.get(level));
            for (final Flag flag : mFlags.keySet()) o.put(flag.name(), mFlags.get(flag));
        } catch (final JSONException e) {
            throw new IllegalStateException(e);
        }
        return o.toString();
    }

    public static void reset(final Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().remove(PREF_KEY).apply();
    }

    /** A copy that can be edited without touching the one the keyboard is drawing with. */
    public static CustomTheme edit(final Context context) {
        return fromJson(context, raw(context));
    }

    public static CustomTheme fromJson(final Context context, final String json) {
        final CustomTheme theme = parse(json);
        theme.resolve(context);
        return theme;
    }

    private static CustomTheme parse(final String raw) {
        final CustomTheme theme = new CustomTheme();
        theme.mRaw = raw;
        if (raw.isEmpty()) return theme;
        try {
            final JSONObject o = new JSONObject(raw);
            theme.preset = pick(Preset.values(), o.optString("preset"), theme.preset);
            theme.background = pick(Background.values(), o.optString("background"),
                    theme.background);
            theme.font = pick(Font.values(), o.optString("font"), theme.font);
            theme.imageVersion = o.optInt("imageVersion");
            for (final Role role : Role.values()) {
                if (o.has(role.name())) theme.colors.put(role, o.optInt(role.name()));
            }
            for (final Level level : Level.values()) {
                if (o.has(level.name())) theme.set(level, o.optInt(level.name()));
            }
            for (final Flag flag : Flag.values()) {
                if (o.has(flag.name())) theme.set(flag, o.optBoolean(flag.name()));
            }
        } catch (final JSONException e) {
            theme.mRaw = "";
        }
        return theme;
    }

    private static <E extends Enum<E>> E pick(final E[] values, final String name,
            final E fallback) {
        for (final E value : values) {
            if (value.name().equals(name)) return value;
        }
        return fallback;
    }

    private void resolve(final Context context) {
        resolve(context, KeyboardTheme.getKeyboardTheme(context).mThemeId);
    }

    /** Resolves the colors against the stock theme [themeId], after an edit. */
    public void resolve(final Context context, final int themeId) {
        final boolean dark = themeId == KeyboardTheme.THEME_ID_LXX_DARK;
        mLxx = dark || themeId == KeyboardTheme.THEME_ID_LXX_LIGHT;
        switch (preset) {
            case GRAPHITE:
                base(0xFF1C1C1E, 0xFF2C2C2E, 0xFF48484A, 0xFFE5372D, 0xFFFFFFFF); break;
            case AMOLED:
                base(0xFF000000, 0xFF141414, 0xFF262626, 0xFF0B84FF, 0xFFFFFFFF); break;
            case LIGHT:
                base(0xFFE8EAED, 0xFFFFFFFF, 0xFFD2D5DA, 0xFF1A73E8, 0xFF1C1C1E); break;
            case MIDNIGHT:
                base(0xFF0F1B33, 0xFF1C2B4D, 0xFF2D4373, 0xFF64B5F6, 0xFFEAF2FF); break;
            case FOREST:
                base(0xFF0F1F17, 0xFF1D3628, 0xFF2F5741, 0xFF6FCF97, 0xFFE6F4EA); break;
            case ROSE:
                base(0xFF2B1720, 0xFF432634, 0xFF6B3A50, 0xFFFF80AB, 0xFFFFE4EC); break;
            case OCEAN:
                base(0xFF06282E, 0xFF0E434C, 0xFF14636E, 0xFF4DD0E1, 0xFFE0F7FA); break;
            case MATERIAL_YOU:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    base(context.getColor(dark ? android.R.color.system_neutral1_900
                                    : android.R.color.system_neutral1_100),
                            context.getColor(dark ? android.R.color.system_neutral1_800
                                    : android.R.color.system_neutral1_10),
                            context.getColor(dark ? android.R.color.system_accent2_700
                                    : android.R.color.system_accent2_100),
                            context.getColor(dark ? android.R.color.system_accent1_300
                                    : android.R.color.system_accent1_600),
                            context.getColor(dark ? android.R.color.system_neutral1_50
                                    : android.R.color.system_neutral1_900));
                    break;
                }
                // Fall through: no dynamic colors before Android 12.
            default:
                stock(context, dark);
                break;
        }
        for (final Role role : colors.keySet()) mPalette.put(role, colors.get(role));
    }

    private void stock(final Context context, final boolean dark) {
        base(context.getResources().getColor(dark ? R.color.gb_background_dark
                        : R.color.gb_background_light),
                context.getResources().getColor(dark ? R.color.gb_key_dark
                        : R.color.gb_key_light),
                context.getResources().getColor(dark ? R.color.gb_functional_dark
                        : R.color.gb_functional_light),
                0,
                context.getResources().getColor(dark ? R.color.gb_text_dark
                        : R.color.gb_text_light));
        mPalette.put(Role.ACCENT, mPalette.get(Role.TEXT));
        mPalette.put(Role.ENTER, mPalette.get(Role.FUNCTIONAL));
    }

    private void base(final int background, final int key, final int functional,
            final int accent, final int text) {
        mPalette.put(Role.BACKGROUND, background);
        mPalette.put(Role.BACKGROUND_END, functional);
        mPalette.put(Role.KEY, key);
        mPalette.put(Role.SPACEBAR, key);
        mPalette.put(Role.FUNCTIONAL, functional);
        mPalette.put(Role.ENTER, accent);
        mPalette.put(Role.TEXT, text);
        mPalette.put(Role.FUNCTIONAL_TEXT, text);
        mPalette.put(Role.HINT, withAlpha(text, 0x99));
        mPalette.put(Role.SUGGESTION, text);
        mPalette.put(Role.ACCENT, accent);
    }

    public static int withAlpha(final int color, final int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    /** The chosen typeface, or null to keep the theme's. */
    public Typeface typeface() {
        final boolean bold = get(Flag.BOLD);
        if (font == Font.DEFAULT && !bold) return null;
        return Typeface.create(font.mFamily, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    public float textScale() {
        return get(Level.TEXT_SIZE) / 100f;
    }

    public float hintScale() {
        return get(Level.HINT_SIZE) / 100f;
    }

    /** Overrides the theme colors of [params]. Safe to call repeatedly. */
    public void applyColors(final KeyDrawParams params) {
        final int text = color(Role.TEXT);
        final int hint = color(Role.HINT);
        params.mTextColor = text;
        params.mTextInactivatedColor = hint;
        params.mTextShadowColor = 0x99000000;
        params.mFunctionalTextColor = color(Role.FUNCTIONAL_TEXT);
        params.mHintLetterColor = hint;
        params.mHintLabelColor = hint;
        params.mShiftedLetterHintInactivatedColor = hint;
        params.mShiftedLetterHintActivatedColor = text;
        params.mPreviewTextColor = text;
        final Typeface typeface = typeface();
        if (typeface != null) params.mTypeface = typeface;
    }
}

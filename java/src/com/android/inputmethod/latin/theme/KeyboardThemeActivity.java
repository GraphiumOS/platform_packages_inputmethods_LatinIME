/*
 * GraphiumOS: all keyboard theme settings on one page. The real keyboard stays open below
 * them and redraws on every change; leaving without Save puts the old theme back.
 */
package com.android.inputmethod.latin.theme;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.android.inputmethod.keyboard.KeyboardTheme;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class KeyboardThemeActivity extends Activity {
    private static final int REQUEST_IMAGE = 1;
    private static final int[] SWATCHES = {
        0xFFFFFFFF, 0xFF000000, 0xFF1C1C1E, 0xFF8E8E93, 0xFFE5372D, 0xFFFF9500, 0xFFFFCC00,
        0xFF34C759, 0xFF00A39B, 0xFF0B57D0, 0xFF64B5F6, 0xFF7E57C2, 0xFFEC407A,
    };

    private static final String STATE_THEME = "theme";
    private static final String STATE_APPEARANCE = "appearance";
    private static final String STATE_ORIGINAL_THEME = "original_theme";
    private static final String STATE_ORIGINAL_APPEARANCE = "original_appearance";
    private static final int[] APPEARANCES = {
        KeyboardTheme.THEME_ID_AUTO_DARK, KeyboardTheme.THEME_ID_LXX_LIGHT,
        KeyboardTheme.THEME_ID_LXX_DARK,
    };
    private static final String[] APPEARANCE_LABELS = {"System default", "Light", "Dark"};

    private CustomTheme mTheme;
    private int mAppearance;
    private LinearLayout mControls;
    /** What to put back unless the user saves. */
    private String mOriginalTheme;
    private int mOriginalAppearance;
    private boolean mSaved;

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setTheme(android.R.style.Theme_DeviceDefault_DayNight);
        }
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        if (savedInstanceState == null) {
            mTheme = CustomTheme.edit(this);
            mAppearance = KeyboardTheme.getSelectedKeyboardThemeId(this);
            mOriginalTheme = CustomTheme.raw(this);
            mOriginalAppearance = mAppearance;
        } else {
            mTheme = CustomTheme.fromJson(this, savedInstanceState.getString(STATE_THEME));
            mAppearance = savedInstanceState.getInt(STATE_APPEARANCE);
            mOriginalTheme = savedInstanceState.getString(STATE_ORIGINAL_THEME);
            mOriginalAppearance = savedInstanceState.getInt(STATE_ORIGINAL_APPEARANCE);
        }

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @SuppressWarnings("deprecation")
            @Override public WindowInsets onApplyWindowInsets(final View v,
                    final WindowInsets insets) {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(),
                        insets.getSystemWindowInsetBottom());
                return insets.consumeSystemWindowInsets();
            }
        });

        final TextView title = text("Keyboard theme", 24);
        title.setPadding(dp(20), dp(16), dp(20), 0);
        root.addView(title);

        mControls = new LinearLayout(this);
        mControls.setOrientation(LinearLayout.VERTICAL);
        mControls.setPadding(dp(20), 0, dp(20), dp(16));
        final ScrollView scroll = new ScrollView(this);
        scroll.addView(mControls);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        final EditText input = new EditText(this);
        input.setHint("Type here to try the keyboard");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSingleLine(true);
        final LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.setMargins(dp(16), 0, dp(16), 0);
        root.addView(input, inputParams);
        root.addView(bottomBar());
        setContentView(root);

        buildControls();
        input.requestFocus();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Puts the unsaved changes back on the keyboard after a visit to another screen.
        if (!mSaved) apply();
    }

    @Override
    protected void onStop() {
        if (!mSaved && !isChangingConfigurations()) {
            final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
            prefs.edit().putString(CustomTheme.PREF_KEY, mOriginalTheme).apply();
            if (mOriginalTheme.isEmpty()) CustomTheme.reset(this);
            KeyboardTheme.saveKeyboardThemeId(mOriginalAppearance, prefs);
        }
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(final Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_THEME, mTheme.toJson());
        outState.putInt(STATE_APPEARANCE, mAppearance);
        outState.putString(STATE_ORIGINAL_THEME, mOriginalTheme);
        outState.putInt(STATE_ORIGINAL_APPEARANCE, mOriginalAppearance);
    }

    private View bottomBar() {
        final LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(8), dp(16), dp(8));
        bar.addView(barButton("Reset", android.R.attr.borderlessButtonStyle,
                new View.OnClickListener() {
                    @Override public void onClick(final View v) { reset(); }
                }));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        bar.addView(barButton("Cancel", android.R.attr.borderlessButtonStyle,
                new View.OnClickListener() {
                    @Override public void onClick(final View v) { finish(); }
                }));
        bar.addView(barButton("Save", android.R.attr.buttonStyle, new View.OnClickListener() {
            @Override public void onClick(final View v) { save(); }
        }));
        return bar;
    }

    private Button barButton(final String label, final int style,
            final View.OnClickListener click) {
        final Button button = new Button(this, null, style);
        button.setText(label);
        button.setOnClickListener(click);
        return button;
    }

    private void reset() {
        mTheme = CustomTheme.fromJson(this, "");
        mAppearance = KeyboardTheme.DEFAULT_THEME_ID;
        apply();
        buildControls();
    }

    private void save() {
        apply();
        mSaved = true;
        ThemeDrawables.deleteOtherImages(this, mTheme.imageVersion);
        finish();
    }

    /** The light or dark stock theme that the chosen appearance stands for right now. */
    private int stockThemeId() {
        if (mAppearance != KeyboardTheme.THEME_ID_AUTO_DARK) return mAppearance;
        final boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return night ? KeyboardTheme.THEME_ID_LXX_DARK : KeyboardTheme.THEME_ID_LXX_LIGHT;
    }

    private void buildControls() {
        mControls.removeAllViews();

        section("Appearance");
        int appearance = 0;
        for (int i = 0; i < APPEARANCES.length; i++) {
            if (APPEARANCES[i] == mAppearance) appearance = i;
        }
        choices(APPEARANCE_LABELS, appearance, new Choice() {
            @Override public void pick(final int index) {
                mAppearance = APPEARANCES[index];
                apply();
                buildControls();
            }
        });

        section("Theme");
        final CustomTheme.Preset[] presets = CustomTheme.Preset.values();
        choices(labels(presets), mTheme.preset.ordinal(), new Choice() {
            @Override public void pick(final int index) {
                // Custom colors would hide the chosen theme.
                mTheme.preset = presets[index];
                mTheme.colors.clear();
                apply();
                buildControls();
            }
        });

        section("Background");
        final CustomTheme.Background[] backgrounds = CustomTheme.Background.values();
        choices(labels(backgrounds), mTheme.background.ordinal(), new Choice() {
            @Override public void pick(final int index) {
                mTheme.background = backgrounds[index];
                if (mTheme.background == CustomTheme.Background.IMAGE && !ThemeDrawables
                        .imageFile(KeyboardThemeActivity.this, mTheme.imageVersion).exists()) {
                    pickImage();
                }
                apply();
                buildControls();
            }
        });
        if (mTheme.background == CustomTheme.Background.IMAGE) {
            button("Choose picture", new View.OnClickListener() {
                @Override public void onClick(final View v) { pickImage(); }
            });
            slider(CustomTheme.Level.IMAGE_DIM);
        }
        if (mTheme.background == CustomTheme.Background.GRADIENT) {
            slider(CustomTheme.Level.GRADIENT_ANGLE);
        }

        section("Colors");
        for (final CustomTheme.Role role : CustomTheme.Role.values()) {
            if (role == CustomTheme.Role.BACKGROUND_END
                    && mTheme.background != CustomTheme.Background.GRADIENT) {
                continue;
            }
            color(role);
        }

        section("Keys");
        slider(CustomTheme.Level.KEY_OPACITY);
        slider(CustomTheme.Level.CORNER_RADIUS);
        slider(CustomTheme.Level.KEY_GAP);
        slider(CustomTheme.Level.BORDER);
        slider(CustomTheme.Level.SHADOW);
        toggle(CustomTheme.Flag.ROUND_ENTER);

        section("Text");
        final CustomTheme.Font[] fonts = CustomTheme.Font.values();
        choices(labels(fonts), mTheme.font.ordinal(), new Choice() {
            @Override public void pick(final int index) {
                mTheme.font = fonts[index];
                apply();
                buildControls();
            }
        });
        slider(CustomTheme.Level.TEXT_SIZE);
        toggle(CustomTheme.Flag.BOLD);
        toggle(CustomTheme.Flag.TEXT_SHADOW);
        toggle(CustomTheme.Flag.SHOW_HINTS);
        slider(CustomTheme.Level.HINT_SIZE);

        section("Size");
        slider(CustomTheme.Level.HEIGHT);
        slider(CustomTheme.Level.BOTTOM_PADDING);

    }

    /** Writes the settings, which the input method picks up at once. */
    private void apply() {
        // Keep the stock keyboard when nothing is customized.
        if (mTheme.toJson().equals(CustomTheme.fromJson(this, "").toJson())) {
            CustomTheme.reset(this);
        } else {
            mTheme.save(this);
        }
        if (mAppearance != KeyboardTheme.getSelectedKeyboardThemeId(this)) {
            KeyboardTheme.saveKeyboardThemeId(mAppearance,
                    PreferenceManager.getDefaultSharedPreferences(this));
        }
        mTheme.resolve(this, stockThemeId());
    }

    private interface Choice {
        void pick(int index);
    }

    private static String[] labels(final Enum<?>[] values) {
        final String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            final Enum<?> value = values[i];
            if (value instanceof CustomTheme.Preset) {
                labels[i] = ((CustomTheme.Preset) value).label;
            } else if (value instanceof CustomTheme.Background) {
                labels[i] = ((CustomTheme.Background) value).label;
            } else {
                labels[i] = ((CustomTheme.Font) value).label;
            }
        }
        return labels;
    }

    private void add(final View view) {
        mControls.addView(view, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private TextView text(final String value, final int sp) {
        final TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setPadding(0, dp(10), 0, dp(4));
        return view;
    }

    private void section(final String title) {
        add(text(title, 20));
    }

    private void button(final String label, final View.OnClickListener click) {
        final Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(click);
        add(button);
    }

    private LinearLayout scrollingRow() {
        final LinearLayout row = new LinearLayout(this);
        final HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        add(scroll);
        return row;
    }

    private TextView chip(final LinearLayout row, final String label, final Integer fill,
            final boolean selected, final View.OnClickListener click) {
        final TextView chip = new TextView(this);
        chip.setText(selected ? "\u2713 " + label : label);
        chip.setGravity(Gravity.CENTER);
        chip.setMinWidth(dp(40));
        chip.setPadding(dp(12), 0, dp(12), 0);
        if (fill != null) {
            final boolean light = (Color.red(fill) * 299 + Color.green(fill) * 587
                    + Color.blue(fill) * 114) / 1000 > 140;
            chip.setTextColor(light ? Color.BLACK : Color.WHITE);
        }
        final GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(20));
        background.setColor(fill != null ? fill : selected ? 0x553F8CFF : Color.TRANSPARENT);
        background.setStroke(dp(1), Color.GRAY);
        chip.setBackground(background);
        chip.setOnClickListener(click);
        final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        params.setMargins(0, dp(2), dp(8), dp(2));
        row.addView(chip, params);
        return chip;
    }

    private void choices(final String[] labels, final int selected, final Choice choice) {
        final LinearLayout row = scrollingRow();
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            chip(row, labels[i], null, i == selected, new View.OnClickListener() {
                @Override public void onClick(final View v) { choice.pick(index); }
            });
        }
    }

    /** "Theme" (no override), the presets, and a hex entry. */
    private void color(final CustomTheme.Role role) {
        add(text(role.label, 14));
        final LinearLayout row = scrollingRow();
        final Integer current = mTheme.colors.get(role);
        fillColors(row, role);
    }

    private void fillColors(final LinearLayout row, final CustomTheme.Role role) {
        row.removeAllViews();
        final Integer current = mTheme.colors.get(role);
        chip(row, "Theme", null, current == null, colorClick(row, role, null));
        boolean isSwatch = false;
        for (final int swatch : SWATCHES) {
            final boolean selected = current != null && current == swatch;
            isSwatch |= selected;
            chip(row, "", swatch, selected, colorClick(row, role, swatch)).setContentDescription(
                    role.label + String.format(" #%06X", swatch & 0xFFFFFF));
        }
        final Integer custom = current != null && !isSwatch ? current : null;
        chip(row, "Custom\u2026", custom, custom != null, new View.OnClickListener() {
            @Override public void onClick(final View v) { askHex(row, role); }
        });
    }

    private View.OnClickListener colorClick(final LinearLayout row, final CustomTheme.Role role,
            final Integer color) {
        return new View.OnClickListener() {
            @Override public void onClick(final View v) { setColor(row, role, color); }
        };
    }

    /** Refills only [row], so that no row loses its scroll position. */
    private void setColor(final LinearLayout row, final CustomTheme.Role role,
            final Integer color) {
        if (color == null) {
            mTheme.colors.remove(role);
        } else {
            mTheme.colors.put(role, color);
        }
        apply();
        fillColors(row, role);
    }

    private void askHex(final LinearLayout row, final CustomTheme.Role role) {
        final EditText input = new EditText(this);
        input.setHint("#RRGGBB or #AARRGGBB");
        input.setSingleLine(true);
        input.setText(String.format("#%08X", mTheme.color(role)));
        new AlertDialog.Builder(this)
                .setTitle(role.label)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(final DialogInterface dialog, final int which) {
                        final String hex = input.getText().toString().trim().replace("#", "");
                        if (hex.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
                            setColor(row, role, Color.parseColor("#" + hex));
                        } else {
                            Toast.makeText(KeyboardThemeActivity.this, "Not a hex color",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    private void slider(final CustomTheme.Level level) {
        final TextView title = text(level.label + ": " + mTheme.get(level), 14);
        add(title);
        final SeekBar bar = new SeekBar(this);
        bar.setMax(level.max - level.min);
        bar.setProgress(mTheme.get(level) - level.min);
        bar.setContentDescription(level.label);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(final SeekBar s, final int progress,
                    final boolean fromUser) {
                if (!fromUser) return;
                mTheme.set(level, level.min + progress);
                title.setText(level.label + ": " + (level.min + progress));
                apply();
            }
            @Override public void onStartTrackingTouch(final SeekBar s) {}
            @Override public void onStopTrackingTouch(final SeekBar s) {}
        });
        add(bar);
    }

    private void toggle(final CustomTheme.Flag flag) {
        final Switch view = new Switch(this);
        view.setText(flag.label);
        view.setChecked(mTheme.get(flag));
        view.setPadding(0, dp(8), 0, dp(8));
        view.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(final CompoundButton b, final boolean checked) {
                mTheme.set(flag, checked);
                apply();
            }
        });
        add(view);
    }

    private void pickImage() {
        final Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*");
        startActivityForResult(intent, REQUEST_IMAGE);
    }

    @Override
    protected void onActivityResult(final int request, final int result, final Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQUEST_IMAGE || result != RESULT_OK || data == null) return;
        final Uri uri = data.getData();
        // Unique, so that a cached older picture is never taken for this one.
        final int version = (int) (System.currentTimeMillis() / 1000);
        new Thread(new Runnable() {
            @Override public void run() {
                final boolean saved = saveImage(uri, version);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!saved) {
                            Toast.makeText(KeyboardThemeActivity.this,
                                    "Could not read that picture", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        mTheme.background = CustomTheme.Background.IMAGE;
                        mTheme.imageVersion = version;
                        apply();
                        buildControls();
                    }
                });
            }
        }).start();
    }

    /** Stores a copy of the picture, scaled down to about the width of the screen. */
    private boolean saveImage(final Uri uri, final int version) {
        try {
            final BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, options);
            }
            final int target = getResources().getDisplayMetrics().widthPixels;
            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize
                    > target * 2) {
                options.inSampleSize *= 2;
            }
            options.inJustDecodeBounds = false;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                final Bitmap bitmap = BitmapFactory.decodeStream(in, null, options);
                if (bitmap == null) return false;
                try (FileOutputStream out = new FileOutputStream(
                        ThemeDrawables.imageFile(this, version))) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
                }
            }
            return true;
        } catch (final IOException | SecurityException e) {
            return false;
        }
    }

    private int dp(final int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

/*
 * GraphiumOS: the pages that replace the keyboard, laid out like Gboard: the menu of the
 * toolbar, the clipboard and the text editing keys.
 */
package com.android.inputmethod.latin.panel;

import com.android.inputmethod.latin.theme.CustomTheme;
import com.android.inputmethod.latin.theme.ThemeDrawables;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.android.inputmethod.latin.R;

import java.util.ArrayList;
import java.util.List;

public final class GraphiumPanelView extends FrameLayout implements ClipboardHistory.Listener {

    /** What the panel needs from the input method. */
    public interface Host {
        /** Back to the keyboard. */
        void closePanel();
        void showEmoji();
        void showSettings();
        void showThemeSettings();
        /** Opens the dialog that adds a clipboard item. */
        void addClip();
        InputConnection getInputConnection();
        /** Commits [text] as typed, after the text that is being composed. */
        void commitText(String text);
        /** Sends a key press with the meta state, e.g. KeyEvent.META_SHIFT_ON. */
        void sendKey(int keyCode, int metaState);
    }

    public enum Page { MENU, CLIPBOARD, TEXT_EDITING }

    private static final int REPEAT_DELAY_MS = 400;
    private static final int REPEAT_INTERVAL_MS = 50;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final ClipboardHistory mClipboard;
    private Host mHost;
    private Page mPage = Page.MENU;
    private boolean mEditMode;
    private boolean mSelecting;
    private final List<Long> mSelected = new ArrayList<>();
    private ScrollView mClipScroll;

    private int mBackground, mKey, mFunctional, mText, mHint, mAccent;

    public GraphiumPanelView(final Context context, final AttributeSet attrs) {
        super(context, attrs);
        mClipboard = ClipboardHistory.getInstance(context);
        loadColors();
    }

    public void setHost(final Host host) {
        mHost = host;
    }

    private void loadColors() {
        final boolean dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        mBackground = getResources().getColor(dark ? R.color.gb_background_dark
                : R.color.gb_background_light, null);
        mKey = getResources().getColor(dark ? R.color.gb_key_dark : R.color.gb_key_light, null);
        mFunctional = getResources().getColor(dark ? R.color.gb_functional_dark
                : R.color.gb_functional_light, null);
        mText = getResources().getColor(dark ? R.color.gb_text_dark : R.color.gb_text_light, null);
        mHint = getResources().getColor(dark ? R.color.gb_hint_dark : R.color.gb_hint_light, null);
        mAccent = mFunctional;
        final CustomTheme theme = CustomTheme.get(getContext());
        if (theme.isActive()) {
            mBackground = theme.color(CustomTheme.Role.BACKGROUND);
            mKey = theme.color(CustomTheme.Role.KEY);
            mFunctional = theme.color(CustomTheme.Role.FUNCTIONAL);
            mText = theme.color(CustomTheme.Role.TEXT);
            mHint = theme.color(CustomTheme.Role.HINT);
            mAccent = mFunctional;
        }
    }

    /** Shows [page], as high as [height] pixels, which is the height of the keyboard. */
    public void show(final Page page, final int height) {
        loadColors();
        mPage = page;
        mEditMode = false;
        mSelecting = false;
        mSelected.clear();
        mClipScroll = null;
        if (height > 0) setMinimumHeight(height);
        mClipboard.setListener(this);
        rebuild();
        setVisibility(VISIBLE);
    }

    public void hide() {
        mHandler.removeCallbacksAndMessages(null);
        mClipboard.setListener(null);
        mEditMode = false;
        setVisibility(GONE);
    }

    @Override
    public void onClipsChanged() {
        mHandler.post(new Runnable() {
            @Override
            public void run() {
                if (mPage == Page.CLIPBOARD && getVisibility() == VISIBLE) rebuild();
            }
        });
    }

    // ---- building ------------------------------------------------------------------------

    private void rebuild() {
        removeAllViews();
        final CustomTheme theme = CustomTheme.get(getContext());
        if (theme.isActive()) {
            setBackground(ThemeDrawables.background(getContext(), theme));
        } else {
            setBackgroundColor(mBackground);
        }
        switch (mPage) {
            case MENU: buildMenu(); break;
            case CLIPBOARD: buildClipboard(); break;
            case TEXT_EDITING: buildTextEditing(); break;
        }
    }

    private void buildMenu() {
        final LinearLayout root = column();
        // Like the toolbar: close, clipboard.
        final LinearLayout bar = row();
        bar.addView(round(R.drawable.ic_gp_close, true, new OnClickListener() {
            @Override public void onClick(final View v) { mHost.closePanel(); }
        }), size(44, 44, 8, 4, 0, 4));
        bar.addView(round(R.drawable.ic_gp_clipboard, false, new OnClickListener() {
            @Override public void onClick(final View v) { open(Page.CLIPBOARD); }
        }), size(44, 44, 8, 4, 0, 4));
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        final LinearLayout grid = column();
        grid.setPadding(dp(16), dp(12), dp(16), dp(8));
        addMenuRow(grid,
                chip(R.drawable.ic_gp_settings, "Settings", new OnClickListener() {
                    @Override public void onClick(final View v) { mHost.showSettings(); }
                }),
                chip(R.drawable.ic_gp_clipboard, "Clipboard", new OnClickListener() {
                    @Override public void onClick(final View v) { open(Page.CLIPBOARD); }
                }));
        addMenuRow(grid,
                chip(R.drawable.ic_gp_emoji, "Emoji", new OnClickListener() {
                    @Override public void onClick(final View v) { mHost.showEmoji(); }
                }),
                chip(R.drawable.ic_gp_palette, "Theme", new OnClickListener() {
                    @Override public void onClick(final View v) { mHost.showThemeSettings(); }
                }));
        addMenuRow(grid,
                chip(R.drawable.ic_gp_text, "Text editing", new OnClickListener() {
                    @Override public void onClick(final View v) { open(Page.TEXT_EDITING); }
                }),
                null);
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void addMenuRow(final LinearLayout grid, final View left, final View right) {
        final LinearLayout r = row();
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        r.addView(left, lp);
        if (right != null) {
            r.addView(right, lp);
        } else {
            r.addView(new View(getContext()), lp);
        }
        grid.addView(r, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private View chip(final int icon, final String label, final OnClickListener click) {
        final LinearLayout c = row();
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), 0, dp(10), 0);
        c.setBackground(rounded(mKey, 28));
        c.setOnClickListener(click);
        final ImageView i = new ImageView(getContext());
        i.setImageResource(icon);
        i.setColorFilter(mText, PorterDuff.Mode.SRC_IN);
        c.addView(i, new LinearLayout.LayoutParams(dp(26), dp(26)));
        final TextView t = label(label, 17, mText);
        final LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        tl.setMargins(dp(12), 0, 0, 0);
        t.setMaxLines(1);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            t.setAutoSizeTextTypeUniformWithConfiguration(11, 17, 1, TypedValue.COMPLEX_UNIT_SP);
        }
        c.addView(t, tl);
        final ImageView chevron = new ImageView(getContext());
        chevron.setImageResource(R.drawable.ic_gp_right);
        chevron.setColorFilter(mText, PorterDuff.Mode.SRC_IN);
        c.addView(chevron, new LinearLayout.LayoutParams(dp(22), dp(22)));
        return c;
    }

    private void buildClipboard() {
        final LinearLayout root = column();
        // Header.
        final LinearLayout bar = row();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        final int selectedCount = mSelected.size();
        if (mEditMode) {
            bar.addView(round(R.drawable.ic_gp_close, true, new OnClickListener() {
                @Override public void onClick(final View v) {
                    mEditMode = false;
                    mSelected.clear();
                    rebuild();
                }
            }), size(44, 44, 8, 4, 0, 4));
            bar.addView(titleView(selectedCount == 0 ? "Select Items"
                    : selectedCount + " selected"), weight());
            bar.addView(round(R.drawable.ic_gp_delete, selectedCount > 0,
                    selectedCount == 0 ? null : new OnClickListener() {
                        @Override public void onClick(final View v) {
                            mClipboard.delete(new ArrayList<>(mSelected));
                            mSelected.clear();
                        }
                    }), size(44, 44, 0, 4, 4, 4));
            bar.addView(round(R.drawable.ic_gp_pin, selectedCount > 0,
                    selectedCount == 0 ? null : new OnClickListener() {
                        @Override public void onClick(final View v) {
                            mClipboard.togglePin(new ArrayList<>(mSelected));
                        }
                    }), size(44, 44, 0, 4, 4, 4));
            bar.addView(round(R.drawable.ic_gp_add, selectedCount == 0, selectedCount != 0 ? null
                    : new OnClickListener() {
                        @Override public void onClick(final View v) {
                            mHost.addClip();
                        }
                    }), size(44, 44, 0, 4, 8, 4));
        } else {
            bar.addView(round(R.drawable.ic_gp_back, true, new OnClickListener() {
                @Override public void onClick(final View v) { open(Page.MENU); }
            }), size(44, 44, 8, 4, 0, 4));
            bar.addView(titleView("Clipboard"), weight());
            bar.addView(toggle(mClipboard.isEnabled()), size(52, 30, 0, 11, 8, 11));
            bar.addView(round(R.drawable.ic_gp_edit, true, new OnClickListener() {
                @Override public void onClick(final View v) {
                    mEditMode = true;
                    rebuild();
                }
            }), size(44, 44, 0, 4, 8, 4));
        }
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        // Body: the clips in two columns, or the tips.
        final int scrollY = mClipScroll == null ? 0 : mClipScroll.getScrollY();
        final ScrollView scroll = new ScrollView(getContext());
        mClipScroll = scroll;
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout body = column();
        body.setPadding(dp(8), 0, dp(8), dp(8));
        final List<ClipboardHistory.Clip> clips = mClipboard.getClips();
        if (clips.isEmpty()) {
            body.addView(label("Tips", 14, mHint), padded(8, 4, 8, 4));
            addCards(body, new String[] {
                    "Welcome to the clipboard, any text that you copy will be saved here.",
                    "Tap on a clip to paste it in the text box.",
                    "Touch and hold a clip to select it. Unpinned clips will be deleted after 1 hour.",
                    "Use the edit icon to pin, add or delete clips." }, null);
        } else {
            final List<String> texts = new ArrayList<>();
            final List<ClipboardHistory.Clip> list = new ArrayList<>(clips);
            for (final ClipboardHistory.Clip c : list) texts.add(c.text);
            addCards(body, texts.toArray(new String[0]), list);
        }
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        if (!mClipboard.isEnabled() && clips.isEmpty() && !mEditMode) addTurnOnCard();
        if (scrollY > 0) {
            scroll.post(new Runnable() {
                @Override public void run() { scroll.scrollTo(0, scrollY); }
            });
        }
    }

    /** The cards, in two columns that are filled alternately by height. */
    private void addCards(final LinearLayout body, final String[] texts,
            final List<ClipboardHistory.Clip> clips) {
        final LinearLayout cols = row();
        cols.setBaselineAligned(false);
        final LinearLayout left = column();
        final LinearLayout right = column();
        cols.addView(left, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cols.addView(right, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int leftLines = 0, rightLines = 0;
        for (int i = 0; i < texts.length; i++) {
            final int lines = 2 + Math.min(6, texts[i].length() / 22);
            final boolean toLeft = leftLines <= rightLines;
            final View card = clips == null ? tipCard(texts[i]) : clipCard(clips.get(i));
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            (toLeft ? left : right).addView(card, lp);
            if (toLeft) leftLines += lines; else rightLines += lines;
        }
        body.addView(cols);
    }

    private View tipCard(final String text) {
        final TextView t = label(text, 16, mText);
        t.setPadding(dp(16), dp(16), dp(16), dp(16));
        t.setBackground(rounded(mKey, 16));
        return t;
    }

    private View clipCard(final ClipboardHistory.Clip clip) {
        final FrameLayout card = new FrameLayout(getContext());
        final boolean selected = mSelected.contains(clip.id);
        card.setBackground(rounded(selected ? mFunctional : mKey, 16));
        final TextView t = label(clip.text, 16, mText);
        t.setMaxLines(6);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(16), dp(clip.pinned ? 36 : 16), dp(mEditMode ? 44 : 16), dp(16));
        card.addView(t);
        if (clip.pinned) {
            final ImageView pin = new ImageView(getContext());
            pin.setImageResource(R.drawable.ic_gp_pin);
            pin.setColorFilter(mHint, PorterDuff.Mode.SRC_IN);
            final LayoutParams pl = new LayoutParams(dp(18), dp(18), Gravity.TOP | Gravity.START);
            pl.setMargins(dp(12), dp(10), 0, 0);
            card.addView(pin, pl);
        }
        if (mEditMode) {
            final ImageView box = new ImageView(getContext());
            box.setImageResource(selected ? R.drawable.ic_gp_check : 0);
            box.setColorFilter(mText, PorterDuff.Mode.SRC_IN);
            box.setPadding(dp(3), dp(3), dp(3), dp(3));
            box.setBackground(circleOutline(selected ? mAccent : Color.TRANSPARENT, mText));
            final LayoutParams bl = new LayoutParams(dp(26), dp(26), Gravity.TOP | Gravity.END);
            bl.setMargins(0, dp(10), dp(10), 0);
            card.addView(box, bl);
        }
        card.setOnClickListener(new OnClickListener() {
            @Override public void onClick(final View v) {
                if (mEditMode) {
                    if (!mSelected.remove(Long.valueOf(clip.id))) mSelected.add(clip.id);
                    rebuild();
                } else {
                    mHost.commitText(clip.text);
                    mHost.closePanel();
                }
            }
        });
        card.setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(final View v) {
                mEditMode = true;
                if (!mSelected.contains(clip.id)) mSelected.add(clip.id);
                rebuild();
                return true;
            }
        });
        return card;
    }

    /** "Copy more for faster pasting", while the history is off. */
    private void addTurnOnCard() {
        final LinearLayout card = column();
        card.setBackground(rounded(mKey, 24));
        card.setPadding(dp(20), dp(18), dp(20), dp(16));
        final LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        final ImageView i = new ImageView(getContext());
        i.setImageResource(R.drawable.ic_gp_clipboard);
        i.setColorFilter(mAccent, PorterDuff.Mode.SRC_IN);
        head.addView(i, new LinearLayout.LayoutParams(dp(26), dp(26)));
        final TextView title = label("Copy more for faster pasting", 20, mText);
        title.setPadding(dp(12), 0, 0, 0);
        head.addView(title);
        card.addView(head);
        final TextView body = label("The clipboard lets you copy text, keeping it for one hour, "
                + "to quickly paste many things at once.", 16, mText);
        body.setPadding(0, dp(12), 0, dp(12));
        card.addView(body);
        final TextView button = label("Turn on clipboard", 17, mBackground);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(24), dp(12), dp(24), dp(12));
        button.setBackground(rounded(mAccent, 28));
        button.setOnClickListener(new OnClickListener() {
            @Override public void onClick(final View v) {
                mClipboard.setEnabled(true);
                // What is on the clipboard now is the first clip.
                mClipboard.addCurrentClip(false);
            }
        });
        final LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.gravity = Gravity.END;
        card.addView(button, bl);
        final LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT, Gravity.TOP);
        lp.setMargins(dp(8), dp(52), dp(8), 0);
        addView(card, lp);
    }

    private void buildTextEditing() {
        final LinearLayout root = column();
        final LinearLayout bar = row();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(round(R.drawable.ic_gp_back, true, new OnClickListener() {
            @Override public void onClick(final View v) { open(Page.MENU); }
        }), size(44, 44, 8, 4, 0, 4));
        bar.addView(titleView("Text editing"), weight());
        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        final LinearLayout body = column();
        body.setPadding(dp(8), dp(4), dp(8), dp(8));

        // Top block: left | up/select/down | right | select all/copy/paste.
        final LinearLayout top = row();
        top.addView(arrowKey(R.drawable.ic_gp_left, KeyEvent.KEYCODE_DPAD_LEFT), cell(1f));
        final LinearLayout mid = column();
        mid.addView(arrowKey(R.drawable.ic_gp_up, KeyEvent.KEYCODE_DPAD_UP), stacked());
        final TextView select = keyLabel("Select", mSelecting ? mFunctional : mKey);
        select.setOnClickListener(new OnClickListener() {
            @Override public void onClick(final View v) {
                mSelecting = !mSelecting;
                rebuild();
            }
        });
        mid.addView(select, stacked());
        mid.addView(arrowKey(R.drawable.ic_gp_down, KeyEvent.KEYCODE_DPAD_DOWN), stacked());
        top.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        top.addView(arrowKey(R.drawable.ic_gp_right, KeyEvent.KEYCODE_DPAD_RIGHT), cell(1f));
        final LinearLayout actions = column();
        actions.addView(actionKey("Select all", android.R.id.selectAll), stacked());
        actions.addView(actionKey("Copy", android.R.id.copy), stacked());
        actions.addView(actionKey("Paste", android.R.id.paste), stacked());
        top.addView(actions, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT,
                1f));
        body.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0,
                3f));

        // Bottom row: start of line, end of line, delete.
        final LinearLayout bottom = row();
        bottom.addView(arrowKey(R.drawable.ic_gp_first, KeyEvent.KEYCODE_MOVE_HOME),
                cell(1.5f));
        bottom.addView(arrowKey(R.drawable.ic_gp_last, KeyEvent.KEYCODE_MOVE_END),
                cell(1.5f));
        final ImageView del = iconKey(R.drawable.ic_gp_backspace, mFunctional);
        bindRepeat(del, KeyEvent.KEYCODE_DEL, false);
        bottom.addView(del, cell(1f));
        body.addView(bottom, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0,
                1f));
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0,
                1f));
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private View arrowKey(final int icon, final int keyCode) {
        final ImageView v = iconKey(icon, mKey);
        bindRepeat(v, keyCode, true);
        return v;
    }

    private View actionKey(final String text, final int menuAction) {
        final TextView t = keyLabel(text, mFunctional);
        t.setOnClickListener(new OnClickListener() {
            @Override public void onClick(final View v) {
                final InputConnection ic = mHost.getInputConnection();
                if (ic != null) ic.performContextMenuAction(menuAction);
            }
        });
        return t;
    }

    /** A key that repeats while it is held. Arrows select when "Select" is on. */
    private void bindRepeat(final View view, final int keyCode, final boolean arrows) {
        final Runnable[] repeat = new Runnable[1];
        repeat[0] = new Runnable() {
            @Override public void run() {
                press(keyCode, arrows);
                mHandler.postDelayed(this, REPEAT_INTERVAL_MS);
            }
        };
        view.setOnTouchListener(new OnTouchListener() {
            @Override public boolean onTouch(final View v, final MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.setPressed(true);
                        press(keyCode, arrows);
                        mHandler.postDelayed(repeat[0], REPEAT_DELAY_MS);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.setPressed(false);
                        mHandler.removeCallbacks(repeat[0]);
                        return true;
                }
                return true;
            }
        });
    }

    private void press(final int keyCode, final boolean arrows) {
        final boolean selecting = arrows && mSelecting
                && keyCode != KeyEvent.KEYCODE_DEL;
        mHost.sendKey(keyCode, selecting ? KeyEvent.META_SHIFT_ON : 0);
    }

    private void open(final Page page) {
        mPage = page;
        mEditMode = false;
        mSelecting = false;
        mSelected.clear();
        rebuild();
    }

    // ---- small view helpers --------------------------------------------------------------

    private int dp(final int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }

    private LinearLayout column() {
        final LinearLayout l = new LinearLayout(getContext());
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        final LinearLayout l = new LinearLayout(getContext());
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private LinearLayout.LayoutParams size(final int w, final int h, final int l, final int t,
            final int r, final int b) {
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(w), dp(h));
        lp.setMargins(dp(l), dp(t), dp(r), dp(b));
        return lp;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams padded(final int l, final int t, final int r, final int b) {
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(l), dp(t), dp(r), dp(b));
        return lp;
    }

    /** A key in a row: shares the width by [weight] and fills the height. */
    private LinearLayout.LayoutParams cell(final float weight) {
        return margins(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT,
                weight));
    }

    /** A key in a column: fills the width and shares the height equally. */
    private LinearLayout.LayoutParams stacked() {
        return margins(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private LinearLayout.LayoutParams margins(final LinearLayout.LayoutParams lp) {
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        return lp;
    }

    private TextView label(final String text, final int sp, final int color) {
        final TextView t = new TextView(getContext());
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private TextView titleView(final String text) {
        final TextView t = label(text, 22, mText);
        t.setPadding(dp(16), 0, 0, 0);
        return t;
    }

    private GradientDrawable rounded(final int color, final int radiusDp) {
        final GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable circleOutline(final int fill, final int stroke) {
        final GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        d.setStroke(dp(2), stroke);
        return d;
    }

    /** A round button of the header: filled if [active], else only the icon. */
    private ImageView round(final int icon, final boolean active, final OnClickListener click) {
        final ImageView v = new ImageView(getContext());
        v.setImageResource(icon);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        v.setPadding(dp(10), dp(10), dp(10), dp(10));
        v.setColorFilter(active ? mText : mHint, PorterDuff.Mode.SRC_IN);
        final GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(active ? mKey : Color.TRANSPARENT);
        v.setBackground(bg);
        if (click != null) v.setOnClickListener(click);
        return v;
    }

    /** The on/off switch of the clipboard history. */
    private View toggle(final boolean on) {
        final FrameLayout track = new FrameLayout(getContext());
        track.setBackground(rounded(on ? mText : mKey, 15));
        final View thumb = new View(getContext());
        thumb.setBackground(rounded(on ? mBackground : mHint, 11));
        final LayoutParams lp = new LayoutParams(dp(22), dp(22),
                Gravity.CENTER_VERTICAL | (on ? Gravity.END : Gravity.START));
        lp.setMargins(dp(4), 0, dp(4), 0);
        track.addView(thumb, lp);
        track.setContentDescription(on ? "Clipboard on" : "Clipboard off");
        track.setOnClickListener(new OnClickListener() {
            @Override public void onClick(final View v) {
                mClipboard.setEnabled(!on);
                if (!on) mClipboard.addCurrentClip(false);
            }
        });
        return track;
    }

    private ImageView iconKey(final int icon, final int color) {
        final ImageView v = new ImageView(getContext());
        v.setImageResource(icon);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        v.setColorFilter(mText, PorterDuff.Mode.SRC_IN);
        v.setBackground(rounded(color, 16));
        return v;
    }

    private TextView keyLabel(final String text, final int color) {
        final TextView t = label(text, 17, mText);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(color, 16));
        return t;
    }
}

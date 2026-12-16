/*
 * GraphiumOS: the clipboard history of the keyboard, like the clipboard of Gboard.
 * Text that is copied while the history is on is kept for one hour, unless it is pinned.
 */
package com.android.inputmethod.latin.panel;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

public final class ClipboardHistory {
    private static final String TAG = "GMsg/ClipboardHistory";
    private static final String PREFS = "graphium_clipboard";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_CLIPS = "clips";
    private static final long KEEP_MILLIS = 60L * 60L * 1000L;
    private static final int MAX_CLIPS = 100;

    public static final class Clip {
        public final long id;
        public final String text;
        public final long time;
        public boolean pinned;

        Clip(final long id, final String text, final long time, final boolean pinned) {
            this.id = id;
            this.text = text;
            this.time = time;
            this.pinned = pinned;
        }
    }

    public interface Listener {
        void onClipsChanged();
    }

    private static ClipboardHistory sInstance;

    private final Context mContext;
    private final SharedPreferences mPrefs;
    private final ClipboardManager mClipboard;
    private final List<Clip> mClips = new ArrayList<>();
    private Listener mListener;
    private boolean mRegistered;

    private final ClipboardManager.OnPrimaryClipChangedListener mClipListener =
            new ClipboardManager.OnPrimaryClipChangedListener() {
                @Override
                public void onPrimaryClipChanged() {
                    onClipboardChanged();
                }
            };

    public static synchronized ClipboardHistory getInstance(final Context context) {
        if (sInstance == null) {
            sInstance = new ClipboardHistory(context.getApplicationContext());
        }
        return sInstance;
    }

    private ClipboardHistory(final Context context) {
        mContext = context;
        mPrefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        mClipboard = context.getSystemService(ClipboardManager.class);
        load();
        if (isEnabled()) {
            register();
        }
    }

    public void setListener(final Listener listener) {
        mListener = listener;
    }

    public boolean isEnabled() {
        return mPrefs.getBoolean(KEY_ENABLED, false);
    }

    public void setEnabled(final boolean enabled) {
        mPrefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
        if (enabled) {
            register();
        } else {
            unregister();
        }
        notifyChanged();
    }

    private void register() {
        if (mRegistered || mClipboard == null) return;
        mClipboard.addPrimaryClipChangedListener(mClipListener);
        mRegistered = true;
    }

    private void unregister() {
        if (!mRegistered || mClipboard == null) return;
        mClipboard.removePrimaryClipChangedListener(mClipListener);
        mRegistered = false;
    }

    /** The clips, pinned first, then the newest first. Clips older than one hour are dropped. */
    public synchronized List<Clip> getClips() {
        removeExpired();
        final List<Clip> sorted = new ArrayList<>(mClips);
        Collections.sort(sorted, (a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return Long.compare(b.time, a.time);
        });
        return sorted;
    }

    /** Adds the text that is on the clipboard now. Returns false if there is none. */
    public boolean addCurrentClip(final boolean pinned) {
        final String text = currentClipText();
        if (text == null) return false;
        add(text, pinned);
        return true;
    }

    public synchronized void add(final String text, final boolean pinned) {
        if (text == null || text.isEmpty()) return;
        // The same text is kept once, as the newest.
        boolean wasPinned = pinned;
        for (final Iterator<Clip> it = mClips.iterator(); it.hasNext();) {
            final Clip c = it.next();
            if (c.text.equals(text)) {
                wasPinned |= c.pinned;
                it.remove();
            }
        }
        mClips.add(new Clip(System.nanoTime(), text, System.currentTimeMillis(), wasPinned));
        while (mClips.size() > MAX_CLIPS) {
            // Drop the oldest unpinned clip.
            Clip oldest = null;
            for (final Clip c : mClips) {
                if (!c.pinned && (oldest == null || c.time < oldest.time)) oldest = c;
            }
            if (oldest == null) break;
            mClips.remove(oldest);
        }
        save();
        notifyChanged();
    }

    public synchronized void delete(final List<Long> ids) {
        for (final Iterator<Clip> it = mClips.iterator(); it.hasNext();) {
            if (ids.contains(it.next().id)) it.remove();
        }
        save();
        notifyChanged();
    }

    /** Pins the clips, or unpins them if all of them are pinned already. */
    public synchronized void togglePin(final List<Long> ids) {
        boolean allPinned = true;
        for (final Clip c : mClips) {
            if (ids.contains(c.id) && !c.pinned) allPinned = false;
        }
        for (final Clip c : mClips) {
            if (ids.contains(c.id)) c.pinned = !allPinned;
        }
        save();
        notifyChanged();
    }

    private void onClipboardChanged() {
        final String text = currentClipText();
        if (text != null) add(text, false);
    }

    private String currentClipText() {
        try {
            if (mClipboard == null || !mClipboard.hasPrimaryClip()) return null;
            final ClipData clip = mClipboard.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return null;
            final CharSequence text = clip.getItemAt(0).coerceToText(mContext);
            return text == null || text.length() == 0 ? null : text.toString();
        } catch (final RuntimeException e) {
            // The clipboard can't be read, e.g. when the keyboard isn't the focused app.
            Log.w(TAG, "Can't read the clipboard", e);
            return null;
        }
    }

    private void removeExpired() {
        final long now = System.currentTimeMillis();
        boolean removed = false;
        for (final Iterator<Clip> it = mClips.iterator(); it.hasNext();) {
            final Clip c = it.next();
            if (!c.pinned && now - c.time > KEEP_MILLIS) {
                it.remove();
                removed = true;
            }
        }
        if (removed) save();
    }

    private void notifyChanged() {
        final Listener listener = mListener;
        if (listener != null) listener.onClipsChanged();
    }

    private void load() {
        mClips.clear();
        final String json = mPrefs.getString(KEY_CLIPS, null);
        if (json == null) return;
        try {
            final JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                final JSONObject o = array.getJSONObject(i);
                mClips.add(new Clip(o.getLong("id"), o.getString("text"), o.getLong("time"),
                        o.optBoolean("pinned")));
            }
        } catch (final JSONException e) {
            Log.w(TAG, "Can't read the saved clips", e);
            mClips.clear();
        }
    }

    private void save() {
        final JSONArray array = new JSONArray();
        try {
            for (final Clip c : mClips) {
                array.put(new JSONObject().put("id", c.id).put("text", c.text)
                        .put("time", c.time).put("pinned", c.pinned));
            }
        } catch (final JSONException e) {
            Log.w(TAG, "Can't save the clips", e);
            return;
        }
        mPrefs.edit().putString(KEY_CLIPS, array.toString()).apply();
    }
}

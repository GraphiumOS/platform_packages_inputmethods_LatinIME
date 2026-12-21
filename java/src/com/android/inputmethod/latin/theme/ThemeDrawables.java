/*
 * GraphiumOS: the key and keyboard backgrounds of a custom theme.
 */
package com.android.inputmethod.latin.theme;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;

import com.android.inputmethod.latin.R;

import java.io.File;

public final class ThemeDrawables {
    private ThemeDrawables() {}

    private static final String IMAGE_PREFIX = "keyboard_background_";

    /** Each chosen picture has its own file, so that cancelling a change keeps the old one. */
    public static File imageFile(final Context context, final int version) {
        return new File(context.getFilesDir(), IMAGE_PREFIX + version);
    }

    /** Removes the pictures that the saved theme does not use. */
    static void deleteOtherImages(final Context context, final int version) {
        final File keep = imageFile(context, version);
        final File[] files = context.getFilesDir().listFiles();
        if (files == null) return;
        for (final File file : files) {
            if (file.getName().startsWith(IMAGE_PREFIX) && !file.equals(keep)) file.delete();
        }
    }

    // The decoded picture, shared by the keyboard and emoji backgrounds.
    private static Bitmap sImage;
    private static int sImageVersion = -1;

    private static Bitmap image(final Context context, final int version) {
        if (sImage == null || sImageVersion != version) {
            sImage = BitmapFactory.decodeFile(imageFile(context, version).getPath());
            sImageVersion = version;
        }
        return sImage;
    }

    /** The background of the whole keyboard. */
    public static Drawable background(final Context context, final CustomTheme theme) {
        return new Backdrop(theme, theme.background == CustomTheme.Background.IMAGE
                ? image(context, theme.imageVersion) : null);
    }

    /** The balloon over a pressed key, keeping the geometry of the [stock] one. */
    public static Drawable keyPreview(final Context context, final CustomTheme theme,
            final Drawable stock) {
        return card(context, theme, stock, 4, 2, 4, 6);
    }

    /** The panel behind the long-press popup. */
    public static Drawable popupPanel(final Context context, final CustomTheme theme,
            final Drawable stock) {
        return card(context, theme, stock, 4, 2, 4, 8);
    }

    /** [left] to [bottom] are the margins, in dp, that the stock image leaves for its shadow. */
    private static Drawable card(final Context context, final CustomTheme theme,
            final Drawable stock, final int left, final int top, final int right,
            final int bottom) {
        final float dp = context.getResources().getDisplayMetrics().density;
        final Rect padding = new Rect();
        // A panel without padding is the transparent one, which has no shadow margins either.
        final boolean hasPadding = stock != null && stock.getPadding(padding)
                && !padding.isEmpty();
        final Rect margins = hasPadding ? new Rect(Math.round(left * dp), Math.round(top * dp),
                Math.round(right * dp), Math.round(bottom * dp)) : new Rect();
        return new Card(theme, dp, padding, margins,
                stock == null ? -1 : stock.getIntrinsicWidth(),
                stock == null ? -1 : stock.getIntrinsicHeight());
    }

    /** A letter key, or the space bar with [role] set to SPACEBAR. */
    public static Drawable key(final Context context, final CustomTheme theme,
            final CustomTheme.Role role) {
        final StateListDrawable states = new StateListDrawable();
        final int fill = keyFill(theme, theme.color(role));
        states.addState(new int[] {android.R.attr.state_empty, android.R.attr.state_pressed},
                shape(context, theme, pressed(fill), false));
        states.addState(new int[] {android.R.attr.state_empty}, new Shape(0, 0, 0, 0, 0, 0));
        states.addState(new int[] {android.R.attr.state_pressed},
                shape(context, theme, pressed(fill), false));
        states.addState(new int[] {}, shape(context, theme, fill, false));
        return states;
    }

    /** A function key; this drawable also covers shift (checkable) and enter (active). */
    public static Drawable functionalKey(final Context context, final CustomTheme theme) {
        final StateListDrawable states = new StateListDrawable();
        final int fill = keyFill(theme, theme.color(CustomTheme.Role.FUNCTIONAL));
        final int enter = keyFill(theme, theme.color(CustomTheme.Role.ENTER));
        final boolean round = theme.get(CustomTheme.Flag.ROUND_ENTER);
        states.addState(new int[] {android.R.attr.state_active, android.R.attr.state_pressed},
                shape(context, theme, pressed(enter), round));
        states.addState(new int[] {android.R.attr.state_active},
                shape(context, theme, enter, round));
        states.addState(new int[] {android.R.attr.state_checkable, android.R.attr.state_checked,
                android.R.attr.state_pressed}, shape(context, theme, fill, false));
        states.addState(new int[] {android.R.attr.state_checkable, android.R.attr.state_checked},
                shape(context, theme, pressed(fill), false));
        states.addState(new int[] {android.R.attr.state_pressed},
                shape(context, theme, pressed(fill), false));
        states.addState(new int[] {}, shape(context, theme, fill, false));
        return states;
    }

    /** A key of the long-press popup: only the one under the finger is filled. */
    public static Drawable popupKey(final Context context, final CustomTheme theme) {
        final StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed},
                shape(context, theme, theme.color(CustomTheme.Role.FUNCTIONAL), false));
        states.addState(new int[] {}, new Shape(0, 0, 0, 0, 0, 0));
        return states;
    }

    private static int keyFill(final CustomTheme theme, final int color) {
        return CustomTheme.withAlpha(color,
                Color.alpha(color) * theme.get(CustomTheme.Level.KEY_OPACITY) / 100);
    }

    /** Lighter on dark keys, darker on light ones, and visible on transparent ones. */
    private static int pressed(final int color) {
        final boolean light = (Color.red(color) * 299 + Color.green(color) * 587
                + Color.blue(color) * 114) / 1000 > 150;
        final int toward = light ? 0 : 255;
        return Color.argb(Math.max(Color.alpha(color), 90),
                (Color.red(color) * 4 + toward) / 5,
                (Color.green(color) * 4 + toward) / 5,
                (Color.blue(color) * 4 + toward) / 5);
    }

    private static Shape shape(final Context context, final CustomTheme theme, final int fill,
            final boolean pill) {
        final float dp = context.getResources().getDisplayMetrics().density;
        return new Shape(fill,
                (pill ? 100 : theme.get(CustomTheme.Level.CORNER_RADIUS)) * dp,
                theme.get(CustomTheme.Level.KEY_GAP) * dp,
                theme.get(CustomTheme.Level.BORDER) * dp,
                CustomTheme.withAlpha(theme.color(CustomTheme.Role.TEXT), 110),
                theme.get(CustomTheme.Level.SHADOW) * dp);
    }

    /**
     * A rounded key. It insets itself and reports no padding, because KeyboardView grows a key
     * background by its padding, which would cancel an InsetDrawable.
     */
    private static final class Shape extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF mRect = new RectF();
        private final int mFill, mBorderColor;
        private final float mRadius, mGap, mBorder, mShadow;

        Shape(final int fill, final float radius, final float gap, final float border,
                final int borderColor, final float shadow) {
            mFill = fill;
            mRadius = radius;
            mGap = gap;
            mBorder = border;
            mBorderColor = borderColor;
            mShadow = shadow;
        }

        @Override
        public void draw(final Canvas canvas) {
            mRect.set(getBounds());
            mRect.inset(mGap, mGap);
            if (mRect.width() <= 0 || mRect.height() <= 0) return;
            final float radius = Math.min(mRadius,
                    Math.min(mRect.width(), mRect.height()) / 2f);
            mPaint.setStyle(Paint.Style.FILL);
            if (mShadow > 0 && Color.alpha(mFill) > 0) {
                mRect.bottom -= mShadow;
                mRect.offset(0, mShadow);
                mPaint.setColor(0x55000000);
                canvas.drawRoundRect(mRect, radius, radius, mPaint);
                mRect.offset(0, -mShadow);
            }
            mPaint.setColor(mFill);
            canvas.drawRoundRect(mRect, radius, radius, mPaint);
            if (mBorder > 0) {
                mRect.inset(mBorder / 2, mBorder / 2);
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(mBorder);
                mPaint.setColor(mBorderColor);
                canvas.drawRoundRect(mRect, radius, radius, mPaint);
            }
        }

        // Square intrinsic size: keys that keep their background's aspect ratio divide by it.
        @Override public int getIntrinsicWidth() { return 1; }
        @Override public int getIntrinsicHeight() { return 1; }
        @Override public void setAlpha(final int alpha) {}
        @Override public void setColorFilter(final ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** An opaque popup in the letter key color, with dots when it has more keys. */
    private static final class Card extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF mRect = new RectF();
        private final Rect mPadding, mMargins;
        private final int mWidth, mHeight, mFill, mBorderColor, mDotColor;
        private final float mDp, mRadius, mBorder;
        private boolean mHasMoreKeys;

        Card(final CustomTheme theme, final float dp, final Rect padding, final Rect margins,
                final int width, final int height) {
            mDp = dp;
            mPadding = padding;
            mMargins = margins;
            mWidth = width;
            mHeight = height;
            mFill = theme.color(CustomTheme.Role.KEY) | 0xFF000000;
            mDotColor = theme.color(CustomTheme.Role.HINT);
            mBorderColor = CustomTheme.withAlpha(theme.color(CustomTheme.Role.TEXT), 110);
            mRadius = theme.get(CustomTheme.Level.CORNER_RADIUS) * dp;
            mBorder = theme.get(CustomTheme.Level.BORDER) * dp;
        }

        @Override
        public void draw(final Canvas canvas) {
            final Rect b = getBounds();
            mRect.set(b.left + mMargins.left, b.top + mMargins.top,
                    b.right - mMargins.right, b.bottom - mMargins.bottom);
            if (mRect.width() <= 0 || mRect.height() <= 0) return;
            final float radius = Math.min(mRadius,
                    Math.min(mRect.width(), mRect.height()) / 2f);
            mPaint.setStyle(Paint.Style.FILL);
            mRect.offset(0, mDp);
            mPaint.setColor(0x55000000);
            canvas.drawRoundRect(mRect, radius, radius, mPaint);
            mRect.offset(0, -mDp);
            mPaint.setColor(mFill);
            canvas.drawRoundRect(mRect, radius, radius, mPaint);
            if (mBorder > 0) {
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(mBorder);
                mPaint.setColor(mBorderColor);
                canvas.drawRoundRect(mRect, radius, radius, mPaint);
                mPaint.setStyle(Paint.Style.FILL);
            }
            if (mHasMoreKeys) {
                mPaint.setColor(mDotColor);
                for (int i = 0; i < 3; i++) {
                    canvas.drawCircle(mRect.right - (6 + 6 * i) * mDp, mRect.top + 8 * mDp,
                            1.7f * mDp, mPaint);
                }
            }
        }

        @Override public boolean isStateful() { return true; }

        @Override
        protected boolean onStateChange(final int[] state) {
            boolean hasMoreKeys = false;
            for (final int value : state) {
                hasMoreKeys |= value == R.attr.state_has_morekeys;
            }
            if (hasMoreKeys == mHasMoreKeys) return false;
            mHasMoreKeys = hasMoreKeys;
            invalidateSelf();
            return true;
        }

        @Override
        public boolean getPadding(final Rect padding) {
            padding.set(mPadding);
            return !mPadding.isEmpty();
        }

        @Override public int getIntrinsicWidth() { return mWidth; }
        @Override public int getIntrinsicHeight() { return mHeight; }
        @Override public void setAlpha(final int alpha) {}
        @Override public void setColorFilter(final ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Solid, gradient or centre-cropped picture. It has no intrinsic size, so a large picture
     * cannot stretch the keyboard the way a BitmapDrawable background would.
     */
    private static final class Backdrop extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Bitmap mImage;
        private final int mStart, mEnd, mAngle, mDim;
        private final boolean mGradient;

        Backdrop(final CustomTheme theme, final Bitmap image) {
            mImage = image;
            mStart = theme.color(CustomTheme.Role.BACKGROUND);
            mEnd = theme.color(CustomTheme.Role.BACKGROUND_END);
            mGradient = theme.background == CustomTheme.Background.GRADIENT;
            mAngle = theme.get(CustomTheme.Level.GRADIENT_ANGLE);
            mDim = theme.get(CustomTheme.Level.IMAGE_DIM);
        }

        @Override
        public void draw(final Canvas canvas) {
            final Rect b = getBounds();
            if (mImage != null) {
                final float scale = Math.max((float) b.width() / mImage.getWidth(),
                        (float) b.height() / mImage.getHeight());
                final int w = Math.min(mImage.getWidth(), Math.round(b.width() / scale));
                final int h = Math.min(mImage.getHeight(), Math.round(b.height() / scale));
                final int x = (mImage.getWidth() - w) / 2;
                final int y = (mImage.getHeight() - h) / 2;
                mPaint.setColor(Color.BLACK);
                canvas.drawBitmap(mImage, new Rect(x, y, x + w, y + h), b, mPaint);
                mPaint.setColor(Color.argb(255 * mDim / 100, 0, 0, 0));
                canvas.drawRect(b, mPaint);
                return;
            }
            mPaint.setColor(mStart);
            if (mGradient) {
                final double radians = Math.toRadians(mAngle);
                final float dx = (float) Math.cos(radians) * b.width() / 2;
                final float dy = (float) Math.sin(radians) * b.height() / 2;
                mPaint.setColor(Color.BLACK);
                mPaint.setShader(new LinearGradient(b.exactCenterX() - dx, b.exactCenterY() - dy,
                        b.exactCenterX() + dx, b.exactCenterY() + dy, mStart, mEnd,
                        Shader.TileMode.CLAMP));
            }
            canvas.drawRect(b, mPaint);
            mPaint.setShader(null);
        }

        @Override public void setAlpha(final int alpha) {}
        @Override public void setColorFilter(final ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}

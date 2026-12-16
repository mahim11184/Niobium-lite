package com.mahimstudios.niobiumlite.ui;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

/**
 * NiobiumLoadingView
 * ------------------
 * A custom, lightweight, self-contained native Android View designed as a
 * quick-loading / splash screen for "Niobium Lite" by Mahim Studios.
 *
 * Aesthetic Theme: "Balanced Slate-Mist" (Neither harsh pure-white Light Mode
 * nor heavy OLED-black Dark Mode). Uses muted twilight-slate tones (#4B5563 to #64748B)
 * paired with crisp cyan-mint and soft lavender accents for eye comfort.
 *
 * Usage in Activity (No XML required!):
 *   NiobiumLoadingView loadingView = new NiobiumLoadingView(this);
 *   setContentView(loadingView);
 *   loadingView.setOnLoadingCompleteListener(() -> {
 *       // Transition to WebView / Main Browser UI
 *   });
 */
public class NiobiumLoadingView extends View {

    // Callback interface when the quick-load animation finishes
    public interface OnLoadingCompleteListener {
        void onLoadingComplete();
    }

    // Balanced Mid-Tone Color Palette (Not Light, Not Dark)
    private static final int COLOR_BG_CENTER = Color.parseColor("#64748B"); // Muted Cool Slate
    private static final int COLOR_BG_EDGE   = Color.parseColor("#475569"); // Balanced Twilight Grey
    private static final int COLOR_RING_BG   = Color.parseColor("#33CBD5E1"); // Translucent Mist Track
    private static final int COLOR_ACCENT_1  = Color.parseColor("#5EEAD4"); // Soft Teal-Mint
    private static final int COLOR_ACCENT_2  = Color.parseColor("#93C5FD"); // Calm Sky Blue
    private static final int COLOR_TEXT_MAIN = Color.parseColor("#F1F5F9"); // Soft Off-White (Low glare)
    private static final int COLOR_TEXT_SUB  = Color.parseColor("#CBD5E1"); // Muted Silver-Slate

    // Paints
    private Paint bgPaint;
    private Paint cardPaint;
    private Paint cardBorderPaint;
    private Paint trackPaint;
    private Paint outerArcPaint;
    private Paint innerArcPaint;
    private Paint coreGlowPaint;
    private Paint titlePaint;
    private Paint subtitlePaint;
    private Paint studioPaint;
    private Paint progressBarBgPaint;
    private Paint progressBarFillPaint;

    // Geometry & Layout Bounds
    private RectF outerArcRect;
    private RectF innerArcRect;
    private RectF cardRect;
    private RectF progressBgRect;
    private RectF progressFillRect;

    // Animation States
    private float outerAngle = 0f;
    private float innerAngle = 180f;
    private float pulseScale = 1.0f;
    private float loadProgress = 0f; // 0.0f to 1.0f
    private float contentAlpha = 0f;

    private AnimatorSet masterAnimatorSet;
    private OnLoadingCompleteListener completeListener;

    // Configurable quick-load duration (default 1.6 seconds for a snappy browser feel)
    private long loadingDurationMs = 1600L;

    public NiobiumLoadingView(Context context) {
        super(context);
        init();
    }

    public NiobiumLoadingView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public NiobiumLoadingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    /**
     * Initializes all Paint objects, typefaces, and rectangles once to guarantee
     * zero object allocation during onDraw() for 60/120fps smooth performance.
     */
    private void init() {
        setLayerType(LAYER_TYPE_HARDWARE, null);

        bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Frosted mid-tone glass card behind the emblem
        cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardPaint.setColor(Color.parseColor("#26FFFFFF")); // Subtle translucent sheen
        cardPaint.setStyle(Paint.Style.FILL);

        cardBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardBorderPaint.setColor(Color.parseColor("#40FFFFFF"));
        cardBorderPaint.setStyle(Paint.Style.STROKE);
        cardBorderPaint.setStrokeWidth(dpToPx(1.2f));

        // Spinner Track
        trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setColor(COLOR_RING_BG);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(dpToPx(5f));

        // Primary Outer Rotating Arc
        outerArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        outerArcPaint.setStyle(Paint.Style.STROKE);
        outerArcPaint.setStrokeWidth(dpToPx(5f));
        outerArcPaint.setStrokeCap(Paint.Cap.ROUND);

        // Secondary Counter-Rotating Inner Arc
        innerArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerArcPaint.setColor(COLOR_ACCENT_2);
        innerArcPaint.setStyle(Paint.Style.STROKE);
        innerArcPaint.setStrokeWidth(dpToPx(3f));
        innerArcPaint.setStrokeCap(Paint.Cap.ROUND);

        // Center Niobium Core Emblem
        coreGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        coreGlowPaint.setColor(COLOR_ACCENT_1);
        coreGlowPaint.setStyle(Paint.Style.FILL);

        // Browser Title: "NIOBIUM LITE"
        titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(COLOR_TEXT_MAIN);
        titlePaint.setTextSize(spToPx(26f));
        titlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setLetterSpacing(0.12f);

        // Tagline
        subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subtitlePaint.setColor(COLOR_TEXT_SUB);
        subtitlePaint.setTextSize(spToPx(13f));
        subtitlePaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        subtitlePaint.setTextAlign(Paint.Align.CENTER);
        subtitlePaint.setLetterSpacing(0.05f);

        // Studio Branding Footer: "MAHIM STUDIOS"
        studioPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        studioPaint.setColor(COLOR_TEXT_SUB);
        studioPaint.setTextSize(spToPx(11.5f));
        studioPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        studioPaint.setTextAlign(Paint.Align.CENTER);
        studioPaint.setLetterSpacing(0.22f);

        // Sleek Bottom Progress Pill
        progressBarBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressBarBgPaint.setColor(Color.parseColor("#331E293B"));
        progressBarBgPaint.setStyle(Paint.Style.FILL);

        progressBarFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressBarFillPaint.setStyle(Paint.Style.FILL);

        // Pre-allocate RectFs
        outerArcRect = new RectF();
        innerArcRect = new RectF();
        cardRect = new RectF();
        progressBgRect = new RectF();
        progressFillRect = new RectF();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w == 0 || h == 0) return;

        float cx = w / 2f;
        float cy = h * 0.44f; // Slightly above optical center

        // 1. Balanced Radial Gradient Background (Neither bright white nor dark black)
        RadialGradient bgShader = new RadialGradient(
                cx, cy, Math.max(w, h) * 0.75f,
                COLOR_BG_CENTER, COLOR_BG_EDGE,
                Shader.TileMode.CLAMP
        );
        bgPaint.setShader(bgShader);

        // 2. Gradient Shader for Primary Arc
        LinearGradient arcShader = new LinearGradient(
                cx - dpToPx(40), cy - dpToPx(40),
                cx + dpToPx(40), cy + dpToPx(40),
                COLOR_ACCENT_1, COLOR_ACCENT_2,
                Shader.TileMode.CLAMP
        );
        outerArcPaint.setShader(arcShader);
        progressBarFillPaint.setShader(arcShader);

        // 3. Configure Spinner Bounds
        float outerRadius = dpToPx(38f);
        float innerRadius = dpToPx(25f);
        outerArcRect.set(cx - outerRadius, cy - outerRadius, cx + outerRadius, cy + outerRadius);
        innerArcRect.set(cx - innerRadius, cy - innerRadius, cx + innerRadius, cy + innerRadius);

        // 4. Configure Soft Glass Container Card around Logo
        float cardHalfSize = dpToPx(58f);
        cardRect.set(cx - cardHalfSize, cy - cardHalfSize, cx + cardHalfSize, cy + cardHalfSize);

        // 5. Configure Quick-Load Progress Bar
        float barWidth = Math.min(w * 0.52f, dpToPx(210f));
        float barHeight = dpToPx(4.5f);
        float barTop = cy + dpToPx(132f);
        progressBgRect.set(cx - barWidth / 2f, barTop, cx + barWidth / 2f, barTop + barHeight);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAnimations();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimations();
        super.onDetachedFromWindow();
    }

    /**
     * Starts the synchronized entrance, orbital rotation, core pulse,
     * and fast browser engine initialization progress bar.
     */
    public void startAnimations() {
        stopAnimations();

        // Smooth Fade-In
        ValueAnimator fadeAnimator = ValueAnimator.ofFloat(0f, 1f);
        fadeAnimator.setDuration(350);
        fadeAnimator.addUpdateListener(anim -> {
            contentAlpha = (float) anim.getAnimatedValue();
            invalidate();
        });

        // Continuous Outer Ring Spin
        ValueAnimator outerSpin = ValueAnimator.ofFloat(0f, 360f);
        outerSpin.setDuration(1200);
        outerSpin.setRepeatCount(ValueAnimator.INFINITE);
        outerSpin.setInterpolator(new LinearInterpolator());
        outerSpin.addUpdateListener(anim -> {
            outerAngle = (float) anim.getAnimatedValue();
            invalidate();
        });

        // Counter-Rotating Inner Ring
        ValueAnimator innerSpin = ValueAnimator.ofFloat(360f, 0f);
        innerSpin.setDuration(1800);
        innerSpin.setRepeatCount(ValueAnimator.INFINITE);
        innerSpin.setInterpolator(new LinearInterpolator());
        innerSpin.addUpdateListener(anim -> innerAngle = (float) anim.getAnimatedValue());

        // Gentle Breathing Core Pulse
        ValueAnimator pulseAnim = ValueAnimator.ofFloat(0.85f, 1.15f);
        pulseAnim.setDuration(750);
        pulseAnim.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.addUpdateListener(anim -> pulseScale = (float) anim.getAnimatedValue());

        // Quick-Load Progress Bar (Simulates fast WebView warm-up)
        ValueAnimator progressAnim = ValueAnimator.ofFloat(0f, 1f);
        progressAnim.setDuration(loadingDurationMs);
        progressAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        progressAnim.addUpdateListener(anim -> {
            loadProgress = (float) anim.getAnimatedValue();
            if (loadProgress >= 1f && completeListener != null) {
                OnLoadingCompleteListener listener = completeListener;
                completeListener = null; // Prevent duplicate firing
                postDelayed(listener::onLoadingComplete, 120);
            }
        });

        masterAnimatorSet = new AnimatorSet();
        masterAnimatorSet.playTogether(fadeAnimator, outerSpin, innerSpin, pulseAnim, progressAnim);
        masterAnimatorSet.start();
    }

    public void stopAnimations() {
        if (masterAnimatorSet != null) {
            masterAnimatorSet.cancel();
            masterAnimatorSet = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        float cx = w / 2f;
        float cy = h * 0.44f;

        // 1. Draw Balanced Slate-Mist Background
        canvas.drawRect(0, 0, w, h, bgPaint);

        int alphaInt = (int) (contentAlpha * 255);

        // 2. Draw Rounded Glass Icon Tile
        float cornerRadius = dpToPx(28f);
        cardPaint.setAlpha((int) (contentAlpha * 38));
        cardBorderPaint.setAlpha((int) (contentAlpha * 64));
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, cardPaint);
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, cardBorderPaint);

        // 3. Draw Orbital Rings
        trackPaint.setAlpha((int) (contentAlpha * 50));
        outerArcPaint.setAlpha(alphaInt);
        innerArcPaint.setAlpha((int) (contentAlpha * 210));

        canvas.drawCircle(cx, cy, dpToPx(38f), trackPaint);
        canvas.drawArc(outerArcRect, outerAngle, 115f, false, outerArcPaint);
        canvas.drawArc(outerArcRect, outerAngle + 180f, 75f, false, outerArcPaint);
        canvas.drawArc(innerArcRect, innerAngle, 140f, false, innerArcPaint);

        // 4. Draw Pulsing Niobium Core Dot
        coreGlowPaint.setAlpha(alphaInt);
        canvas.drawCircle(cx, cy, dpToPx(6.5f) * pulseScale, coreGlowPaint);

        // 5. Draw Browser Name & Tagline
        titlePaint.setAlpha(alphaInt);
        subtitlePaint.setAlpha((int) (contentAlpha * 220));

        float titleY = cy + dpToPx(92f);
        float subY = titleY + dpToPx(22f);
        canvas.drawText("NIOBIUM LITE", cx, titleY, titlePaint);
        canvas.drawText("Fast • Featherweight • Private", cx, subY, subtitlePaint);

        // 6. Draw Sleek Quick-Load Progress Pill
        progressBarBgPaint.setAlpha((int) (contentAlpha * 75));
        progressBarFillPaint.setAlpha(alphaInt);

        float pillRadius = progressBgRect.height() / 2f;
        canvas.drawRoundRect(progressBgRect, pillRadius, pillRadius, progressBarBgPaint);

        float currentWidth = progressBgRect.width() * loadProgress;
        if (currentWidth > 0) {
            progressFillRect.set(
                    progressBgRect.left,
                    progressBgRect.top,
                    progressBgRect.left + Math.max(currentWidth, progressBgRect.height()),
                    progressBgRect.bottom
            );
            canvas.drawRoundRect(progressFillRect, pillRadius, pillRadius, progressBarFillPaint);
        }

        // 7. Draw "MAHIM STUDIOS" Footer Signature
        studioPaint.setAlpha((int) (contentAlpha * 195));
        float footerY = h - dpToPx(36f);
        canvas.drawText("MAHIM STUDIOS", cx, footerY, studioPaint);
    }

    /**
     * Sets how fast the loading progress bar completes (default: 1600ms).
     */
    public void setLoadingDuration(long durationMs) {
        this.loadingDurationMs = Math.max(400L, durationMs);
    }

    /**
     * Manually update progress if you want to bind it directly to WebView.onProgressChanged().
     */
    public void setManualProgress(int progressPercent) {
        this.loadProgress = Math.max(0f, Math.min(1f, progressPercent / 100f));
        invalidate();
    }

    /**
     * Listener triggered when the quick-load finishes so you can fade out this view
     * and reveal your browser's WebView.
     */
    public void setOnLoadingCompleteListener(OnLoadingCompleteListener listener) {
        this.completeListener = listener;
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()
        );
    }

    private float spToPx(float sp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics()
        );
    }
}
package com.mahimstudios.niobiumlite.ui;

import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;

/**
 * NiobiumLoadingView
 * ------------------
 * Custom native Android View for "Niobium Lite" by Mahim Studios.
 * Matches the official Niobium Lite logo (crisp white circular badge,
 * blended cyan/blue/mint/lavender orb with speed-wave and floating dart)
 * over a balanced mid-tone cool bluish-slate background (neither harsh white
 * nor pitch black).
 */
public class NiobiumLoadingView extends View {

    public interface OnLoadingCompleteListener {
        void onLoadingComplete();
    }

    // Balanced Mid-Tone Bluish Palette (Matches the new Niobium Lite Logo)
    private static final int COLOR_BG_CENTER   = Color.parseColor("#547294"); // Mid-Tone Ocean Slate Blue
    private static final int COLOR_BG_EDGE     = Color.parseColor("#3B526E"); // Deeper Steel-Blue Edge
    private static final int COLOR_ORB_CYAN    = Color.parseColor("#00D4FF"); // Top Bright Cyan
    private static final int COLOR_ORB_MINT    = Color.parseColor("#2EE59D"); // Right Mint-Green
    private static final int COLOR_ORB_VIOLET  = Color.parseColor("#7C69EF"); // Bottom-Left Soft Purple
    private static final int COLOR_ORB_BLUE    = Color.parseColor("#2563EB"); // Left Cobalt Blue
    private static final int COLOR_TEXT_MAIN   = Color.parseColor("#F8FAFC"); // Crisp Off-White
    private static final int COLOR_TEXT_SUB    = Color.parseColor("#CBE0F5"); // Soft Ice-Blue

    // Paints
    private Paint bgPaint;
    private Paint badgeShadowPaint;
    private Paint whiteBadgePaint;
    private Paint innerOrbPaint;
    private Paint waveAccentPaint;
    private Paint exhaustPaint;
    private Paint dartGlowPaint;
    private Paint dartBodyPaint;
    private Paint dartCorePaint;
    private Paint titlePaint;
    private Paint subtitlePaint;
    private Paint studioPaint;
    private Paint progressBarBgPaint;
    private Paint progressBarFillPaint;

    // Reusable Paths & Bounds (Zero allocation in onDraw)
    private Path clipOrbPath;
    private Path wavePath;
    private Path exhaustPath;
    private Path dartOuterPath;
    private Path dartInnerPath;
    private RectF progressBgRect;
    private RectF progressFillRect;

    // Animation States
    private float dartFloatOffset = 0f;
    private float waveShift = 0f;
    private float loadProgress = 0f;
    private float contentAlpha = 0f;

    private AnimatorSet masterAnimatorSet;
    private OnLoadingCompleteListener completeListener;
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

    private void init() {
        setLayerType(LAYER_TYPE_HARDWARE, null);

        bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Soft ambient glow behind the white logo circle
        badgeShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeShadowPaint.setColor(Color.parseColor("#330F172A"));
        badgeShadowPaint.setStyle(Paint.Style.FILL);

        // Crisp White Outer Ring/Badge (matching the logo)
        whiteBadgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        whiteBadgePaint.setColor(Color.WHITE);
        whiteBadgePaint.setStyle(Paint.Style.FILL);

        // Blended Multi-Color Inner Orb
        innerOrbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerOrbPaint.setStyle(Paint.Style.FILL);

        // Translucent swoosh/wave highlights inside the orb
        waveAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        waveAccentPaint.setColor(Color.parseColor("#38FFFFFF"));
        waveAccentPaint.setStyle(Paint.Style.STROKE);
        waveAccentPaint.setStrokeCap(Paint.Cap.ROUND);
        waveAccentPaint.setStrokeWidth(dpToPx(2.8f));

        // Exhaust trail coming from the bottom-left of the dart
        exhaustPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        exhaustPaint.setStyle(Paint.Style.FILL);

        // Translucent outer shell of the dart/rocket
        dartGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dartGlowPaint.setColor(Color.parseColor("#CCFFFFFF"));
        dartGlowPaint.setStyle(Paint.Style.FILL);

        // Crisp inner white dart/rocket body
        dartBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dartBodyPaint.setColor(Color.parseColor("#E6F7FF"));
        dartBodyPaint.setStyle(Paint.Style.FILL);

        // Center bright white chevron core
        dartCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dartCorePaint.setColor(Color.WHITE);
        dartCorePaint.setStyle(Paint.Style.FILL);

        // Typography
        titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(COLOR_TEXT_MAIN);
        titlePaint.setTextSize(spToPx(26f));
        titlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setLetterSpacing(0.12f);

        subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subtitlePaint.setColor(COLOR_TEXT_SUB);
        subtitlePaint.setTextSize(spToPx(13f));
        subtitlePaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        subtitlePaint.setTextAlign(Paint.Align.CENTER);
        subtitlePaint.setLetterSpacing(0.05f);

        studioPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        studioPaint.setColor(COLOR_TEXT_SUB);
        studioPaint.setTextSize(spToPx(11.5f));
        studioPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        studioPaint.setTextAlign(Paint.Align.CENTER);
        studioPaint.setLetterSpacing(0.22f);

        // Progress Bar
        progressBarBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressBarBgPaint.setColor(Color.parseColor("#381E293B"));
        progressBarBgPaint.setStyle(Paint.Style.FILL);

        progressBarFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressBarFillPaint.setStyle(Paint.Style.FILL);

        clipOrbPath = new Path();
        wavePath = new Path();
        exhaustPath = new Path();
        dartOuterPath = new Path();
        dartInnerPath = new Path();
        progressBgRect = new RectF();
        progressFillRect = new RectF();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w == 0 || h == 0) return;

        float cx = w / 2f;
        float cy = h * 0.43f;

        // 1. Mid-Tone Bluish Radial Gradient Background
        RadialGradient bgShader = new RadialGradient(
                cx, cy, Math.max(w, h) * 0.78f,
                COLOR_BG_CENTER, COLOR_BG_EDGE,
                Shader.TileMode.CLAMP
        );
        bgPaint.setShader(bgShader);

        // 2. Blended Cyan -> Mint -> Violet -> Cobalt Sweep Gradient for the Inner Logo Orb
        int[] orbColors = new int[]{
                COLOR_ORB_MINT,   // Right (0 deg)
                COLOR_ORB_VIOLET, // Bottom-left (120 deg)
                COLOR_ORB_BLUE,   // Left (200 deg)
                COLOR_ORB_CYAN,   // Top (280 deg)
                COLOR_ORB_MINT    // Wrap smoothly
        };
        float[] orbPositions = new float[]{0f, 0.35f, 0.58f, 0.80f, 1.0f};
        SweepGradient orbShader = new SweepGradient(cx, cy, orbColors, orbPositions);
        innerOrbPaint.setShader(orbShader);

        // 3. Exhaust Trail Gradient
        float orbRadius = dpToPx(38f);
        LinearGradient exhaustShader = new LinearGradient(
                cx - orbRadius, cy + orbRadius,
                cx, cy,
                Color.parseColor("#E6FFFFFF"),
                Color.parseColor("#22FFFFFF"),
                Shader.TileMode.CLAMP
        );
        exhaustPaint.setShader(exhaustShader);

        // 4. Progress Pill Gradient (Cyan to Mint-Blue)
        float barWidth = Math.min(w * 0.52f, dpToPx(210f));
        float barHeight = dpToPx(4.5f);
        float barTop = cy + dpToPx(134f);
        progressBgRect.set(cx - barWidth / 2f, barTop, cx + barWidth / 2f, barTop + barHeight);

        LinearGradient barShader = new LinearGradient(
                progressBgRect.left, barTop,
                progressBgRect.right, barTop,
                COLOR_ORB_CYAN, COLOR_ORB_MINT,
                Shader.TileMode.CLAMP
        );
        progressBarFillPaint.setShader(barShader);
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

    public void startAnimations() {
        stopAnimations();

        // Smooth entrance fade
        ValueAnimator fadeAnimator = ValueAnimator.ofFloat(0f, 1f);
        fadeAnimator.setDuration(320);
        fadeAnimator.addUpdateListener(anim -> {
            contentAlpha = (float) anim.getAnimatedValue();
            invalidate();
        });

        // Subtle aerodynamic hover animation for the logo dart/rocket
        ValueAnimator hoverAnim = ValueAnimator.ofFloat(-1f, 1f);
        hoverAnim.setDuration(900);
        hoverAnim.setRepeatMode(ValueAnimator.REVERSE);
        hoverAnim.setRepeatCount(ValueAnimator.INFINITE);
        hoverAnim.addUpdateListener(anim -> {
            float val = (float) anim.getAnimatedValue();
            dartFloatOffset = val * dpToPx(2.2f);
            waveShift = val * dpToPx(1.5f);
            invalidate();
        });

        // Fast browser initialization progress
        ValueAnimator progressAnim = ValueAnimator.ofFloat(0f, 1f);
        progressAnim.setDuration(loadingDurationMs);
        progressAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        progressAnim.addUpdateListener(anim -> {
            loadProgress = (float) anim.getAnimatedValue();
            if (loadProgress >= 1f && completeListener != null) {
                OnLoadingCompleteListener listener = completeListener;
                completeListener = null;
                postDelayed(listener::onLoadingComplete, 120);
            }
        });

        masterAnimatorSet = new AnimatorSet();
        masterAnimatorSet.playTogether(fadeAnimator, hoverAnim, progressAnim);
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
        float cy = h * 0.43f;
        int alphaInt = (int) (contentAlpha * 255);

        // 1. Draw Mid-Tone Bluish Background
        canvas.drawRect(0, 0, w, h, bgPaint);

        // 2. Draw Logo Outer White Circle Badge + Soft Elevation Shadow
        float badgeRadius = dpToPx(56f);
        float orbRadius = dpToPx(38f);

        badgeShadowPaint.setAlpha((int) (contentAlpha * 55));
        whiteBadgePaint.setAlpha(alphaInt);

        canvas.drawCircle(cx, cy + dpToPx(4f), badgeRadius + dpToPx(1.5f), badgeShadowPaint);
        canvas.drawCircle(cx, cy, badgeRadius, whiteBadgePaint);

        // 3. Draw Blended Cyan/Mint/Purple/Blue Inner Orb & Vector Rocket-Dart
        canvas.save();
        clipOrbPath.reset();
        clipOrbPath.addCircle(cx, cy, orbRadius, Path.Direction.CW);
        canvas.clipPath(clipOrbPath);

        innerOrbPaint.setAlpha(alphaInt);
        canvas.drawCircle(cx, cy, orbRadius, innerOrbPaint);

        // Subtle Curved Speed-Lines inside the orb (matching the logo)
        waveAccentPaint.setAlpha((int) (contentAlpha * 85));
        wavePath.reset();
        wavePath.moveTo(cx - orbRadius * 0.65f, cy + waveShift);
        wavePath.quadTo(cx - orbRadius * 0.55f, cy - orbRadius * 0.62f, cx + orbRadius * 0.05f, cy - orbRadius * 0.65f);
        canvas.drawPath(wavePath, waveAccentPaint);

        wavePath.reset();
        wavePath.moveTo(cx + orbRadius * 0.05f, cy + orbRadius * 0.68f);
        wavePath.quadTo(cx + orbRadius * 0.62f, cy + orbRadius * 0.58f, cx + orbRadius * 0.65f, cy - waveShift);
        canvas.drawPath(wavePath, waveAccentPaint);

        // Smooth White Exhaust Trail at bottom-left
        exhaustPaint.setAlpha((int) (contentAlpha * 210));
        exhaustPath.reset();
        exhaustPath.moveTo(cx - orbRadius * 0.95f, cy + orbRadius * 0.45f);
        exhaustPath.quadTo(cx - orbRadius * 0.35f, cy + orbRadius * 0.25f, cx - orbRadius * 0.05f, cy + orbRadius * 0.05f);
        exhaustPath.lineTo(cx + orbRadius * 0.08f, cy + orbRadius * 0.18f);
        exhaustPath.quadTo(cx - orbRadius * 0.25f, cy + orbRadius * 0.55f, cx - orbRadius * 0.42f, cy + orbRadius * 0.98f);
        exhaustPath.close();
        canvas.drawPath(exhaustPath, exhaustPaint);

        // Floating Sleek Dart/Rocket Emblem (pointing top-right at 45 degrees)
        float dx = cx + dartFloatOffset;
        float dy = cy - dartFloatOffset;
        float s = orbRadius * 0.68f;

        // Outer translucent aerodynamic halo
        dartGlowPaint.setAlpha((int) (contentAlpha * 145));
        dartOuterPath.reset();
        dartOuterPath.moveTo(dx + s * 0.88f, dy - s * 0.88f); // Nose tip
        dartOuterPath.quadTo(dx + s * 0.10f, dy - s * 0.72f, dx - s * 0.68f, dy - s * 0.10f); // Left wing
        dartOuterPath.quadTo(dx - s * 0.22f, dy + s * 0.06f, dx - s * 0.06f, dy + s * 0.22f); // Tail notch
        dartOuterPath.quadTo(dx + s * 0.10f, dy + s * 0.68f, dx + s * 0.72f, dy - s * 0.10f); // Right wing
        dartOuterPath.close();
        canvas.drawPath(dartOuterPath, dartGlowPaint);

        // Inner crisp white chevron core
        dartCorePaint.setAlpha(alphaInt);
        dartInnerPath.reset();
        dartInnerPath.moveTo(dx + s * 0.44f, dy - s * 0.44f);
        dartInnerPath.lineTo(dx - s * 0.18f, dy - s * 0.16f);
        dartInnerPath.lineTo(dx + s * 0.04f, dy - s * 0.04f);
        dartInnerPath.lineTo(dx + s * 0.16f, dy + s * 0.18f);
        dartInnerPath.close();
        canvas.drawPath(dartInnerPath, dartCorePaint);

        canvas.restore();

        // 4. Draw Browser Name & Tagline
        titlePaint.setAlpha(alphaInt);
        subtitlePaint.setAlpha((int) (contentAlpha * 230));

        float titleY = cy + dpToPx(94f);
        float subY = titleY + dpToPx(22f);
        canvas.drawText("NIOBIUM LITE", cx, titleY, titlePaint);
        canvas.drawText("Fast • Featherweight • Private", cx, subY, subtitlePaint);

        // 5. Draw Sleek Quick-Load Progress Pill
        progressBarBgPaint.setAlpha((int) (contentAlpha * 80));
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

        // 6. Draw "MAHIM STUDIOS" Footer Signature
        studioPaint.setAlpha((int) (contentAlpha * 205));
        float footerY = h - dpToPx(36f);
        canvas.drawText("MAHIM STUDIOS", cx, footerY, studioPaint);
    }

    public void setLoadingDuration(long durationMs) {
        this.loadingDurationMs = Math.max(400L, durationMs);
    }

    public void setManualProgress(int progressPercent) {
        this.loadProgress = Math.max(0f, Math.min(1f, progressPercent / 100f));
        invalidate();
    }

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
package app.niobium.browser;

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
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/** Lightweight animated blue browser splash screen. */
public class NiobiumLoadingView extends View {
    public interface OnLoadingCompleteListener { void onLoadingComplete(); }

    private static final int NAVY = Color.parseColor("#071A35");
    private static final int BLUE = Color.parseColor("#0B3C78");
    private static final int CYAN = Color.parseColor("#55D7FF");
    private static final int WHITE = Color.parseColor("#F4FAFF");
    private Paint bg = new Paint(3), glow = new Paint(3), card = new Paint(3),
            border = new Paint(3), top = new Paint(3), dot = new Paint(3),
            url = new Paint(3), line = new Paint(3), accent = new Paint(3),
            title = new Paint(3), subtitle = new Paint(3), footer = new Paint(3),
            track = new Paint(3), progress = new Paint(3);
    private RectF window = new RectF(), address = new RectF(), bar = new RectF(),
            fill = new RectF(), pageLine1 = new RectF(), pageLine2 = new RectF(),
            pageLine3 = new RectF(), pageBlock = new RectF();
    private AnimatorSet animators;
    private OnLoadingCompleteListener listener;
    private long duration = 1600L;
    private float alpha = 0f, progressValue = 0f, floatOffset = 0f, shine = -1f;

    public NiobiumLoadingView(Context context) { super(context); init(); }
    public NiobiumLoadingView(Context context, AttributeSet attrs) { super(context, attrs); init(); }
    public NiobiumLoadingView(Context context, AttributeSet attrs, int defStyle) { super(context, attrs, defStyle); init(); }

    private float dp(float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }
    private float sp(float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics()); }

    private void init() {
        setLayerType(LAYER_TYPE_HARDWARE, null);
        card.setColor(Color.parseColor("#172C4D"));
        border.setColor(Color.parseColor("#667DB6E8")); border.setStyle(Paint.Style.STROKE); border.setStrokeWidth(dp(1.2f));
        top.setColor(Color.parseColor("#203F68"));
        dot.setColor(CYAN);
        url.setColor(Color.parseColor("#0A2342"));
        line.setColor(Color.parseColor("#A8C9E8"));
        accent.setColor(CYAN);
        title.setColor(WHITE); title.setTextSize(sp(25)); title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD)); title.setTextAlign(Paint.Align.CENTER);
        subtitle.setColor(Color.parseColor("#B8D3EF")); subtitle.setTextSize(sp(13)); subtitle.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL)); subtitle.setTextAlign(Paint.Align.CENTER);
        footer.setColor(Color.parseColor("#8DB4D9")); footer.setTextSize(sp(10)); footer.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD)); footer.setTextAlign(Paint.Align.CENTER);
        track.setColor(Color.parseColor("#45648BAE")); track.setStyle(Paint.Style.FILL);
        progress.setStyle(Paint.Style.FILL);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w,h,oldw,oldh);
        if(w<=0||h<=0)return;
        float cx=w/2f, cy=h*.405f, ww=dp(154), wh=dp(112);
        window.set(cx-ww/2,cy-wh/2,cx+ww/2,cy+wh/2);
        address.set(window.left+dp(12),window.top+dp(23),window.right-dp(12),window.top+dp(39));
        pageBlock.set(window.left+dp(13),window.top+dp(51),window.left+dp(53),window.top+dp(83));
        pageLine1.set(window.left+dp(62),window.top+dp(54),window.right-dp(13),window.top+dp(59));
        pageLine2.set(window.left+dp(62),window.top+dp(65),window.right-dp(24),window.top+dp(70));
        pageLine3.set(window.left+dp(13),window.top+dp(92),window.right-dp(13),window.top+dp(96));
        float bw=Math.min(w*.55f,dp(220)), bh=dp(5), by=cy+dp(119);
        bar.set(cx-bw/2,by,cx+bw/2,by+bh);
        bg.setShader(new LinearGradient(0,0,w,h, new int[]{Color.parseColor("#0A2850"),Color.parseColor("#0756A0"),Color.parseColor("#071B38")},null,Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(cx,cy,Math.max(w,h)*.56f,Color.parseColor("#5535BFFF"),Color.TRANSPARENT,Shader.TileMode.CLAMP));
        progress.setShader(new LinearGradient(bar.left,bar.top,bar.right,bar.bottom,Color.parseColor("#39BFFF"),Color.parseColor("#A3F0FF"),Shader.TileMode.CLAMP));
    }

    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();startAnimations();}
    @Override protected void onDetachedFromWindow(){stopAnimations();super.onDetachedFromWindow();}

    public void startAnimations(){
        stopAnimations(); progressValue=0f; alpha=0f; floatOffset=0f; shine=-1f;
        ValueAnimator fade=ValueAnimator.ofFloat(0f,1f); fade.setDuration(420); fade.addUpdateListener(a->{alpha=(float)a.getAnimatedValue();invalidate();});
        ValueAnimator floatAnim=ValueAnimator.ofFloat(-dp(3),dp(3)); floatAnim.setDuration(1500); floatAnim.setRepeatMode(ValueAnimator.REVERSE); floatAnim.setRepeatCount(ValueAnimator.INFINITE); floatAnim.setInterpolator(new DecelerateInterpolator()); floatAnim.addUpdateListener(a->{floatOffset=(float)a.getAnimatedValue();invalidate();});
        ValueAnimator shineAnim=ValueAnimator.ofFloat(-1f,1.5f); shineAnim.setDuration(1250); shineAnim.setRepeatCount(ValueAnimator.INFINITE); shineAnim.setInterpolator(new LinearInterpolator()); shineAnim.addUpdateListener(a->{shine=(float)a.getAnimatedValue();invalidate();});
        ValueAnimator load=ValueAnimator.ofFloat(0f,1f); load.setDuration(duration); load.setInterpolator(new DecelerateInterpolator(1.5f)); load.addUpdateListener(a->{progressValue=(float)a.getAnimatedValue();invalidate();if(progressValue>=1f&&listener!=null){OnLoadingCompleteListener done=listener;listener=null;postDelayed(done::onLoadingComplete,100);}});
        animators=new AnimatorSet(); animators.playTogether(fade,floatAnim,shineAnim,load); animators.start();
    }
    public void stopAnimations(){if(animators!=null){animators.cancel();animators=null;}}

    @Override protected void onDraw(Canvas c){
        super.onDraw(c); int w=getWidth(),h=getHeight(); if(w==0||h==0)return;
        float cx=w/2f,cy=h*.405f; int a=(int)(255*alpha);
        c.drawRect(0,0,w,h,bg); c.drawRect(0,0,w,h,glow);
        c.save(); c.translate(0,floatOffset);
        card.setAlpha((int)(alpha*245)); border.setAlpha((int)(alpha*210)); top.setAlpha((int)(alpha*255));
        c.drawRoundRect(window,dp(20),dp(20),card); c.drawRoundRect(window,dp(20),dp(20),border);
        RectF header=new RectF(window.left,window.top,window.right,window.top+dp(17));
        Path windowClip = new Path(); windowClip.addRoundRect(window,dp(20),dp(20),Path.Direction.CW); c.save(); c.clipPath(windowClip); c.drawRect(header,top); c.restore();
        dot.setColor(Color.parseColor("#FF8B91")); c.drawCircle(window.left+dp(13),window.top+dp(9),dp(2.2f),dot);
        dot.setColor(Color.parseColor("#FFD36E")); c.drawCircle(window.left+dp(22),window.top+dp(9),dp(2.2f),dot);
        dot.setColor(Color.parseColor("#66E5B7")); c.drawCircle(window.left+dp(31),window.top+dp(9),dp(2.2f),dot);
        url.setAlpha(a); c.drawRoundRect(address,dp(6),dp(6),url);
        accent.setAlpha(a); c.drawCircle(address.left+dp(8),address.centerY(),dp(2.5f),accent);
        line.setAlpha((int)(alpha*150)); c.drawRoundRect(pageBlock,dp(5),dp(5),line);
        line.setAlpha((int)(alpha*180)); c.drawRoundRect(pageLine1,dp(2),dp(2),line);
        line.setAlpha((int)(alpha*125)); c.drawRoundRect(pageLine2,dp(2),dp(2),line);
        line.setAlpha((int)(alpha*90)); c.drawRoundRect(pageLine3,dp(2),dp(2),line);
        // A moving cyan page-highlight sweeps across the browser window.
        if(shine>-0.5f){Paint beam=new Paint(3);beam.setShader(new LinearGradient(window.left+shine*window.width(),window.top,window.left+(shine+.22f)*window.width(),window.bottom,Color.TRANSPARENT,Color.parseColor("#443EDBFF"),Shader.TileMode.CLAMP));Path shineClip = new Path(); shineClip.addRoundRect(window,dp(20),dp(20),Path.Direction.CW);c.save();c.clipPath(shineClip);c.drawRect(window,beam);c.restore();}
        c.restore();
        title.setAlpha(a); subtitle.setAlpha((int)(alpha*230)); footer.setAlpha((int)(alpha*190));
        c.drawText("NIOBIUM LITE",cx,cy+dp(99),title);
        c.drawText("Your lightweight web browser",cx,cy+dp(122),subtitle);
        track.setAlpha((int)(alpha*170)); c.drawRoundRect(bar,dp(4),dp(4),track);
        float fw=bar.width()*progressValue; if(fw>0){fill.set(bar.left,bar.top,bar.left+Math.max(fw,bar.height()),bar.bottom);progress.setAlpha(a);c.drawRoundRect(fill,dp(4),dp(4),progress);}
        c.drawText("MAHIM STUDIOS",cx,h-dp(34),footer);
    }

    public void setLoadingDuration(long durationMs){duration=Math.max(400L,durationMs);}
    public void setManualProgress(int percent){progressValue=Math.max(0f,Math.min(1f,percent/100f));invalidate();}
    public void setOnLoadingCompleteListener(OnLoadingCompleteListener value){listener=value;}
}
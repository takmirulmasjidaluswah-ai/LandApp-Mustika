package app.sid.desa;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Layar pembuka beranimasi: logo muncul membesar dengan efek pantul, kilau cahaya menyapu logo,
 * cincin gelombang, partikel melayang, dan titik pemuatan. Dipasang di atas WebView sampai data awal siap.
 */
final class Splash extends FrameLayout {
    private final List<Animator> loops = new ArrayList<Animator>();
    private final float d;
    private boolean stopped;

    private int dp(float v) {
        return (int) (v * d + 0.5f);
    }

    private static int darken(int c, float f) {
        return Color.rgb((int) (Color.red(c) * f), (int) (Color.green(c) * f), (int) (Color.blue(c) * f));
    }

    private GradientDrawable oval(int fill, int stroke, int strokeW) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        if (strokeW > 0) g.setStroke(strokeW, stroke);
        return g;
    }

    private void loop(ObjectAnimator a, int mode) {
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(mode);
        loops.add(a);
        a.start();
    }

    Splash(Context c, CharSequence name, int color) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setClickable(true); // jangan teruskan sentuhan ke WebView di bawahnya
        setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{color, darken(color, 0.55f)}));

        final int plateSize = dp(136);

        // cincin gelombang di belakang logo
        final View[] rings = new View[2];
        for (int i = 0; i < 2; i++) {
            View r = new View(c);
            r.setBackground(oval(Color.TRANSPARENT, 0x99FFFFFF, dp(2)));
            r.setAlpha(0f);
            LayoutParams lp = new LayoutParams(plateSize, plateSize, Gravity.CENTER);
            lp.bottomMargin = dp(80);
            addView(r, lp);
            rings[i] = r;
        }

        // piringan putih berisi logo + kilau (dipotong bulat)
        final FrameLayout plate = new FrameLayout(c);
        plate.setBackground(oval(Color.WHITE, 0, 0));
        plate.setElevation(dp(12));
        plate.setClipToOutline(true);
        plate.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        final ImageView logo = new ImageView(c);
        logo.setImageResource(R.drawable.splash_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setPadding(dp(14), dp(14), dp(14), dp(14));
        plate.addView(logo, new LayoutParams(-1, -1));
        final View shine = new View(c);
        shine.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00FFFFFF, 0xAAFFFFFF, 0x00FFFFFF}));
        shine.setRotation(18f);
        shine.setAlpha(0f);
        plate.addView(shine, new LayoutParams(dp(46), plateSize + dp(60), Gravity.CENTER));
        LayoutParams pl = new LayoutParams(plateSize, plateSize, Gravity.CENTER);
        pl.bottomMargin = dp(80);
        plate.setAlpha(0f);
        addView(plate, pl);

        // nama aplikasi
        final TextView title = new TextView(c);
        title.setText(String.valueOf(name).toUpperCase());
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setLetterSpacing(0.12f);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(8, 0, 2, 0x66000000);
        title.setAlpha(0f);
        LayoutParams tl = new LayoutParams(-2, -2, Gravity.CENTER);
        tl.topMargin = dp(150);
        tl.leftMargin = dp(24);
        tl.rightMargin = dp(24);
        addView(title, tl);

        final TextView sub = new TextView(c);
        sub.setText("Memuat data\u2026");
        sub.setTextColor(0xCCFFFFFF);
        sub.setTextSize(13);
        sub.setGravity(Gravity.CENTER);
        sub.setAlpha(0f);
        LayoutParams sl = new LayoutParams(-2, -2, Gravity.CENTER);
        sl.topMargin = dp(210);
        addView(sub, sl);

        // tiga titik melompat
        final LinearLayout dotsRow = new LinearLayout(c);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setAlpha(0f);
        final View[] dots = new View[3];
        for (int i = 0; i < 3; i++) {
            View v = new View(c);
            v.setBackground(oval(Color.WHITE, 0, 0));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(8), dp(8));
            dl.leftMargin = dp(4);
            dl.rightMargin = dp(4);
            dotsRow.addView(v, dl);
            dots[i] = v;
        }
        LayoutParams dr = new LayoutParams(-2, -2, Gravity.CENTER);
        dr.topMargin = dp(262);
        addView(dotsRow, dr);

        // ---- animasi masuk ----
        AnimatorSet in = new AnimatorSet();
        ObjectAnimator ps = ObjectAnimator.ofFloat(plate, "scaleX", 0.3f, 1f);
        ObjectAnimator ps2 = ObjectAnimator.ofFloat(plate, "scaleY", 0.3f, 1f);
        ps.setInterpolator(new OvershootInterpolator(1.7f));
        ps2.setInterpolator(new OvershootInterpolator(1.7f));
        ps.setDuration(800);
        ps2.setDuration(800);
        ObjectAnimator pa = ObjectAnimator.ofFloat(plate, "alpha", 0f, 1f).setDuration(420);
        ObjectAnimator lr = ObjectAnimator.ofFloat(logo, "rotation", -28f, 0f).setDuration(950);
        lr.setInterpolator(new DecelerateInterpolator(2f));
        ObjectAnimator ta = ObjectAnimator.ofFloat(title, "alpha", 0f, 1f).setDuration(500);
        ObjectAnimator ty = ObjectAnimator.ofFloat(title, "translationY", dp(24), 0f).setDuration(500);
        ta.setStartDelay(520);
        ty.setStartDelay(520);
        ObjectAnimator sa = ObjectAnimator.ofFloat(sub, "alpha", 0f, 1f).setDuration(400);
        sa.setStartDelay(850);
        ObjectAnimator da = ObjectAnimator.ofFloat(dotsRow, "alpha", 0f, 1f).setDuration(400);
        da.setStartDelay(950);
        in.playTogether(ps, ps2, pa, lr, ta, ty, sa, da);
        in.start();
        loops.add(in);

        // ---- animasi berulang ----
        for (int i = 0; i < 2; i++) {
            ObjectAnimator sx = ObjectAnimator.ofFloat(rings[i], "scaleX", 1f, 2.7f).setDuration(2000);
            ObjectAnimator sy = ObjectAnimator.ofFloat(rings[i], "scaleY", 1f, 2.7f).setDuration(2000);
            ObjectAnimator al = ObjectAnimator.ofFloat(rings[i], "alpha", 0.6f, 0f).setDuration(2000);
            long delay = 650 + i * 1000L;
            sx.setStartDelay(delay);
            sy.setStartDelay(delay);
            al.setStartDelay(delay);
            loop(sx, ObjectAnimator.RESTART);
            loop(sy, ObjectAnimator.RESTART);
            loop(al, ObjectAnimator.RESTART);
        }
        ObjectAnimator bx = ObjectAnimator.ofFloat(logo, "scaleX", 1f, 1.07f).setDuration(1100);
        ObjectAnimator by = ObjectAnimator.ofFloat(logo, "scaleY", 1f, 1.07f).setDuration(1100);
        bx.setStartDelay(1000);
        by.setStartDelay(1000);
        bx.setInterpolator(new AccelerateDecelerateInterpolator());
        by.setInterpolator(new AccelerateDecelerateInterpolator());
        loop(bx, ObjectAnimator.REVERSE);
        loop(by, ObjectAnimator.REVERSE);

        // kilau menyapu logo, lalu jeda
        shine.setAlpha(1f);
        ObjectAnimator sh = ObjectAnimator.ofFloat(shine, "translationX", -plateSize * 0.9f, plateSize * 0.9f).setDuration(2300);
        sh.setStartDelay(900);
        sh.setInterpolator(new Interpolator() {
            @Override
            public float getInterpolation(float t) {
                return t < 0.4f ? t / 0.4f : 1f;
            }
        });
        loop(sh, ObjectAnimator.RESTART);

        sub.setAlpha(0f);
        ObjectAnimator pulse = ObjectAnimator.ofFloat(sub, "alpha", 0.55f, 1f).setDuration(900);
        pulse.setStartDelay(1300);
        loop(pulse, ObjectAnimator.REVERSE);

        for (int i = 0; i < 3; i++) {
            ObjectAnimator j = ObjectAnimator.ofFloat(dots[i], "translationY", 0f, -dp(8)).setDuration(420);
            j.setStartDelay(1000 + i * 140L);
            j.setInterpolator(new AccelerateDecelerateInterpolator());
            loop(j, ObjectAnimator.REVERSE);
        }

        // partikel melayang naik (dimulai setelah ukuran layar diketahui)
        post(new Runnable() {
            @Override
            public void run() {
                spawnParticles();
            }
        });
    }

    private void spawnParticles() {
        if (stopped) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Random rnd = new Random();
        for (int i = 0; i < 12; i++) {
            View p = new View(getContext());
            int s = dp(3 + rnd.nextInt(6));
            p.setBackground(oval(Color.WHITE, 0, 0));
            p.setAlpha(0.18f + rnd.nextFloat() * 0.25f);
            LayoutParams lp = new LayoutParams(s, s, Gravity.TOP | Gravity.START);
            lp.leftMargin = rnd.nextInt(Math.max(1, w - s));
            addView(p, 0, lp);
            p.setTranslationY(h);
            ObjectAnimator up = ObjectAnimator.ofFloat(p, "translationY", h + s, -s * 2f);
            up.setDuration(4500 + rnd.nextInt(4500));
            up.setStartDelay(rnd.nextInt(2500));
            up.setInterpolator(new AccelerateDecelerateInterpolator());
            loop(up, ObjectAnimator.RESTART);
        }
    }

    /** Hilangkan dengan efek memudar sambil sedikit membesar, lalu panggil end. */
    void dismiss(final Runnable end) {
        if (stopped) return;
        stopped = true;
        animate().alpha(0f).scaleX(1.12f).scaleY(1.12f).setDuration(480)
                .setInterpolator(new AccelerateInterpolator(1.2f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        for (Animator a : loops) a.cancel();
                        loops.clear();
                        if (end != null) end.run();
                    }
                }).start();
    }
}

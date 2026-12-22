package com.mag.anyauto.car;

import android.graphics.Rect;
import android.util.Log;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.car.app.AppManager;
import androidx.car.app.CarContext;
import androidx.car.app.CarToast;
import androidx.car.app.Screen;
import androidx.car.app.SurfaceCallback;
import androidx.car.app.SurfaceContainer;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.CarIcon;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.model.MessageInfo;
import androidx.car.app.navigation.model.NavigationTemplate;
import androidx.core.graphics.drawable.IconCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.mag.anyauto.Mirror;
import com.mag.anyauto.Prefs;
import com.mag.anyauto.R;

/**
 * Màn hình chính của ThanhBom launcher trên Android Auto.
 */
final class MirrorScreen extends Screen implements SurfaceCallback, Mirror.Nav {
    private static final String TAG = "AnyAuto.car";
    private final Mirror mirror;
    // 1 = Toàn màn hình, 2 = Chia 2 màn hình, 3 = Chia 3 màn hình
    private int layoutMode = 1;

    MirrorScreen(CarContext c, Mirror mirror) {
        super(c);
        this.mirror = mirror;
        c.getCarService(AppManager.class).setSurfaceCallback(this);
        mirror.setNav(this);
        c.getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Log.d(TAG, "back");
                mirror.back();
            }
        });
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onDestroy(@NonNull LifecycleOwner owner) {
                c.getCarService(AppManager.class).setSurfaceCallback(null);
                mirror.setNav(null);
            }
        });
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        boolean buttons = Prefs.pointerButtons(getCarContext());
        if (buttons && mirror.pointerButtons()) return pointerTemplate();
        ActionStrip.Builder strip = new ActionStrip.Builder();
        if (buttons) {
            strip.addAction(new Action.Builder().setIcon(icon(R.drawable.ic_pointer))
                    .setOnClickListener(() -> pointer(true))
                    .build());
        }
        // Nút đổi ứng dụng
        strip.addAction(new Action.Builder().setIcon(icon(R.drawable.ic_apps))
                .setOnClickListener(this::apps)
                .build());
        // Nút chuyển chế độ màn hình: Toàn MH / Chia 2 / Chia 3
        strip.addAction(new Action.Builder()
                .setTitle(layoutMode == 1 ? "Toàn MH" : (layoutMode == 2 ? "Chia 2" : "Chia 3"))
                .setOnClickListener(this::cycleLayout)
                .build());
        // Nút ẩn/hiện thanh Dock bên trái
        strip.addAction(new Action.Builder().setIcon(icon(R.drawable.ic_nav_bar))
                .setOnClickListener(mirror::toggleNav)
                .build());
        NavigationTemplate.Builder b = new NavigationTemplate.Builder()
                .setActionStrip(strip.build())
                .setMapActionStrip(new ActionStrip.Builder().addAction(Action.PAN).build())
                .setPanModeListener(on -> {
                    Log.d(TAG, "pan mode " + on);
                    mirror.panMode(on);
                });
        problem(b);
        return b.build();
    }

    private void cycleLayout() {
        layoutMode = (layoutMode % 3) + 1;
        String label = layoutMode == 1 ? "Toàn màn hình" : (layoutMode == 2 ? "Chia đôi (2 vùng)" : "Chia 3 (3 vùng)");
        message("ThanhBom launcher · " + label, false);
        invalidate();
    }

    private Template pointerTemplate() {
        ActionStrip strip = new ActionStrip.Builder()
                .addAction(new Action.Builder().setTitle("Chạm").setIcon(icon(R.drawable.ic_touch))
                        .setOnClickListener(mirror::pointerTap)
                        .build())
                .addAction(new Action.Builder().setTitle("Xong").setIcon(icon(R.drawable.ic_check))
                        .setOnClickListener(() -> pointer(false))
                        .build())
                .build();
        ActionStrip arrows = new ActionStrip.Builder()
                .addAction(arrow(R.drawable.ic_arrow_up, Mirror.UP))
                .addAction(arrow(R.drawable.ic_arrow_down, Mirror.DOWN))
                .addAction(arrow(R.drawable.ic_arrow_left, Mirror.LEFT))
                .addAction(arrow(R.drawable.ic_arrow_right, Mirror.RIGHT))
                .build();
        NavigationTemplate.Builder b = new NavigationTemplate.Builder()
                .setActionStrip(strip)
                .setMapActionStrip(arrows)
                .setPanModeListener(on -> {
                    Log.d(TAG, "pan mode " + on);
                    mirror.panMode(on);
                });
        problem(b);
        return b.build();
    }

    private Action arrow(int res, int dir) {
        return new Action.Builder().setIcon(icon(res))
                .setOnClickListener(() -> {
                    Log.d(TAG, "pointer arrow " + dir);
                    mirror.pointerStep(dir);
                })
                .build();
    }

    private void pointer(boolean on) {
        Log.d(TAG, "pointer buttons " + on);
        mirror.pointerButtons(on);
        invalidate();
    }

    private void problem(NavigationTemplate.Builder b) {
        Mirror.Problem p = mirror.problem();
        if (p != null) {
            b.setNavigationInfo(new MessageInfo.Builder(p.title).setText(p.text)
                    .setImage(icon(R.drawable.ic_phone_alert)).build());
        }
    }

    @Override
    public void apps() {
        getScreenManager().push(new AppsScreen(getCarContext(), mirror));
    }

    @Override
    public void message(String text, boolean longer) {
        CarToast.makeText(getCarContext(), text, longer ? CarToast.LENGTH_LONG : CarToast.LENGTH_SHORT).show();
    }

    private CarIcon icon(int res) {
        return new CarIcon.Builder(IconCompat.createWithResource(getCarContext(), res)).build();
    }

    @Override
    public void onSurfaceAvailable(@NonNull SurfaceContainer s) {
        Log.i(TAG, "surface " + s.getWidth() + "x" + s.getHeight() + "@" + s.getDpi());
        if (s.getSurface() == null) return;
        Prefs.setCarSize(getCarContext(), s.getWidth(), s.getHeight());
        mirror.surface(s.getSurface(), s.getWidth(), s.getHeight(), s.getDpi());
    }

    @Override
    public void onVisibleAreaChanged(@NonNull Rect r) {
        Log.d(TAG, "visible area " + r.toShortString());
        mirror.visibleArea(r);
    }

    @Override
    public void onStableAreaChanged(@NonNull Rect r) {
        Log.d(TAG, "stable area " + r.toShortString());
        mirror.stableArea(r);
    }

    @Override
    public void onSurfaceDestroyed(@NonNull SurfaceContainer s) {
        Log.i(TAG, "surface destroyed");
        mirror.surfaceGone(s.getSurface());
    }

    @Override
    public void onClick(float x, float y) {
        Log.d(TAG, "click " + x + "," + y);
        mirror.click(x, y);
    }

    @Override
    public void onScroll(float dx, float dy) {
        Log.d(TAG, "scroll " + dx + "," + dy);
        mirror.scroll(dx, dy);
    }

    @Override
    public void onFling(float vx, float vy) {
        Log.d(TAG, "fling " + vx + "," + vy);
        mirror.fling(vx, vy);
    }

    @Override
    public void onScale(float fx, float fy, float factor) {
        Log.d(TAG, "scale " + fx + "," + fy + " x" + factor);
        mirror.scale(fx, fy, factor);
    }
}

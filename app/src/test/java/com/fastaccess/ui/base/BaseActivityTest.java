package com.fastaccess.ui.base;

import android.content.ComponentName;
import android.graphics.Insets;
import android.graphics.Rect;
import android.view.View;
import android.view.WindowInsets;

import androidx.annotation.NonNull;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.fastaccess.R;
import com.fastaccess.ui.base.mvp.BaseMvp;
import com.fastaccess.ui.base.mvp.presenter.BasePresenter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BaseActivityTest {

    private static final int WIDTH = 1000, HEIGHT = 2000, STATUS_BAR = 60, NAVIGATION_BAR = 100, KEYBOARD = 700;

    public static class PlainActivity extends BaseActivity<BaseMvp.FAView, BasePresenter<BaseMvp.FAView>> {
        boolean handlesBack;
        int backs;

        @Override protected int layout() {
            return R.layout.activity_settings;
        }

        @Override protected boolean isTransparent() {
            return false;
        }

        @Override protected boolean canBack() {
            return true;
        }

        @Override protected boolean isSecured() {
            return true;
        }

        @NonNull @Override public BasePresenter<BaseMvp.FAView> providePresenter() {
            return new BasePresenter<BaseMvp.FAView>() {
                @Override public void onCheckGitHubStatus() {}
            };
        }

        @Override public void onBackPressed() {
            backs++;
            if (!handlesBack) super.onBackPressed();
        }
    }

    public static class DrawerActivity extends PlainActivity {
        @Override protected int layout() {
            return R.layout.trending_activity_layout;
        }
    }

    public static class FittingDrawerActivity extends PlainActivity {
        @Override protected int layout() {
            return R.layout.toolbar_activity_layout;
        }
    }

    @Test public void backReachesTheActivity() {
        PlainActivity activity = create(PlainActivity.class);
        activity.handlesBack = true;
        activity.getOnBackPressedDispatcher().onBackPressed();
        assertEquals(1, activity.backs);
        assertFalse(activity.isFinishing());

        activity.handlesBack = false;
        activity.getOnBackPressedDispatcher().onBackPressed();
        assertEquals(2, activity.backs);
        assertTrue(activity.isFinishing());
    }

    @Test public void backClosesTheDrawerAtTheEnd() {
        DrawerActivity activity = create(DrawerActivity.class);
        layout(activity, 0);
        DrawerLayout drawer = activity.findViewById(R.id.drawer);
        drawer.openDrawer(GravityCompat.END, false);
        assertTrue(drawer.isDrawerOpen(GravityCompat.END));
        activity.getOnBackPressedDispatcher().onBackPressed();
        assertFalse(activity.isFinishing());
    }

    @Test public void contentIsBetweenTheBars() {
        PlainActivity activity = create(PlainActivity.class);
        layout(activity, 0);
        assertEquals(new Rect(0, STATUS_BAR, WIDTH, HEIGHT - NAVIGATION_BAR), bounds(root(activity)));
        layout(activity, KEYBOARD);
        assertEquals(new Rect(0, STATUS_BAR, WIDTH, HEIGHT - KEYBOARD), bounds(root(activity)));
    }

    @Test public void drawerCoversTheStatusBar() {
        FittingDrawerActivity activity = create(FittingDrawerActivity.class);
        layout(activity, 0);
        assertEquals(new Rect(0, 0, WIDTH, HEIGHT - NAVIGATION_BAR), bounds(root(activity)));
        assertEquals(STATUS_BAR, bounds(activity.findViewById(R.id.toolbar)).top);
    }

    private static <T extends PlainActivity> T create(Class<T> type) {
        Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager())
                .addActivityIfNotPresent(new ComponentName(RuntimeEnvironment.getApplication(), type));
        return Robolectric.buildActivity(type).setup().get();
    }

    private static void layout(PlainActivity activity, int keyboard) {
        View decor = activity.getWindow().getDecorView();
        decor.dispatchApplyWindowInsets(new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, STATUS_BAR, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, NAVIGATION_BAR))
                .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, keyboard))
                .build());
        decor.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, WIDTH, HEIGHT);
    }

    private static View root(PlainActivity activity) {
        return ((android.view.ViewGroup) activity.findViewById(android.R.id.content)).getChildAt(0);
    }

    private static Rect bounds(View view) {
        int[] location = new int[2];
        view.getLocationInWindow(location);
        return new Rect(location[0], location[1], location[0] + view.getWidth(), location[1] + view.getHeight());
    }
}

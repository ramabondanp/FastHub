package com.fastaccess.helper;

import android.view.MenuItem;
import android.view.ViewGroup;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.coordinatorlayout.widget.CoordinatorLayout;

import com.google.android.material.behavior.HideBottomViewOnScrollBehavior;
import com.google.android.material.navigation.NavigationBarView;

/**
 * The navigation is at the bottom of the screen on phones, and a rail at the side on tablets and in landscape.
 */
public class NavigationBarHelper {

    /**
     * Shows or hides the bottom navigation. A rail always stays visible.
     */
    @SuppressWarnings("unchecked") public static void setExpanded(@NonNull NavigationBarView navigation, boolean expanded) {
        ViewGroup.LayoutParams params = navigation.getLayoutParams();
        if (!(params instanceof CoordinatorLayout.LayoutParams)) return;
        CoordinatorLayout.Behavior behavior = ((CoordinatorLayout.LayoutParams) params).getBehavior();
        if (!(behavior instanceof HideBottomViewOnScrollBehavior)) return;
        if (expanded) {
            ((HideBottomViewOnScrollBehavior<NavigationBarView>) behavior).slideUp(navigation);
        } else {
            ((HideBottomViewOnScrollBehavior<NavigationBarView>) behavior).slideDown(navigation);
        }
    }

    /**
     * Highlights an item without telling the listener, unlike {@link NavigationBarView#setSelectedItemId(int)}.
     */
    public static void select(@NonNull NavigationBarView navigation, @IdRes int id) {
        MenuItem item = navigation.getMenu().findItem(id);
        if (item != null && !item.isChecked()) item.setChecked(true);
    }
}

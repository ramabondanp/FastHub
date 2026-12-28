package com.fastaccess.ui.widgets;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.coordinatorlayout.widget.CoordinatorLayout;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.snackbar.Snackbar;

/**
 * Keeps the button above the bottom navigation and messages.
 */
@SuppressWarnings("unused")
public class FloatingActionButtonBehavior extends CoordinatorLayout.Behavior<FloatingActionButton> {

    public FloatingActionButtonBehavior() {
        super();
    }

    public FloatingActionButtonBehavior(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override public boolean layoutDependsOn(@NonNull CoordinatorLayout parent, @NonNull FloatingActionButton child, @NonNull View dependency) {
        return dependency instanceof NavigationBarView || dependency instanceof Snackbar.SnackbarLayout;
    }

    @Override public boolean onDependentViewChanged(@NonNull CoordinatorLayout parent, @NonNull FloatingActionButton child, @NonNull View dependency) {
        float translation = 0;
        for (View view : parent.getDependencies(child)) {
            translation = Math.min(translation, view.getTranslationY() - view.getHeight());
        }
        if (child.getTranslationY() == translation) return false;
        child.setTranslationY(translation);
        return true;
    }

    @Override public void onDependentViewRemoved(@NonNull CoordinatorLayout parent, @NonNull FloatingActionButton child, @NonNull View dependency) {
        onDependentViewChanged(parent, child, dependency);
    }
}

package com.fastaccess.provider.tasks.notification;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fastaccess.helper.AppHelper;
import com.fastaccess.helper.BundleConstant;
import com.fastaccess.helper.InputHelper;
import com.fastaccess.helper.PrefGetter;
import com.fastaccess.provider.scheme.SchemeParser;

/**
 * Opens what a notification is about. Android does not let a service that a notification starts open a screen.
 */
public class OpenNotificationActivity extends Activity {

    @NonNull static Intent createIntent(@NonNull Context context, long id, @NonNull String url) {
        return new Intent(context, OpenNotificationActivity.class)
                .putExtra(BundleConstant.ID, id)
                .putExtra(BundleConstant.EXTRA, url);
    }

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        long id = getIntent().getLongExtra(BundleConstant.ID, 0);
        String url = getIntent().getStringExtra(BundleConstant.EXTRA);
        if (id > 0 && url != null) {
            AppHelper.cancelNotification(this, InputHelper.getSafeIntId(id));
            if (!PrefGetter.isMarkAsReadEnabled()) ReadNotificationService.start(this, id);
            SchemeParser.launchUri(getApplicationContext(), Uri.parse(url), true, true);
        }
        finish();
    }
}

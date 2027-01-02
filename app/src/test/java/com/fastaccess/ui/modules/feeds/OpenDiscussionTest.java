package com.fastaccess.ui.modules.feeds;

import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.view.View;

import androidx.fragment.app.FragmentActivity;

import com.fastaccess.data.dao.model.Event;
import com.fastaccess.provider.rest.RestProvider;
import com.fastaccess.provider.scheme.SchemeParser;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowPackageManager;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OpenDiscussionTest {

    private static final String URL = "https://github.com/a/b/discussions/7";

    private FragmentActivity activity;

    @Before public void addBrowser() throws Exception {
        activity = Robolectric.buildActivity(FragmentActivity.class).get();
        ComponentName browser = new ComponentName("browser", "browser.Main");
        ShadowPackageManager packageManager = Shadows.shadowOf(activity.getPackageManager());
        packageManager.addActivityIfNotPresent(browser).exported = true;
        IntentFilter filter = new IntentFilter(Intent.ACTION_VIEW);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        filter.addDataScheme("https");
        packageManager.addIntentFilterForActivity(browser, filter);
    }

    @Test public void opensEventInBrowser() {
        click("{\"number\":7,\"html_url\":\"" + URL + "\"}");
        assertOpened(URL);
        click("{\"number\":7}");
        assertOpened(URL);
    }

    @Test public void opensLinksInBrowser() {
        for (String url : new String[]{URL, URL + "#discussioncomment-1", "https://github.com/a/b/discussions",
                "https://github.com/orgs/a/discussions/7"}) {
            SchemeParser.launchUri(activity, Uri.parse(url));
            assertOpened(url);
        }
    }

    private void click(String discussion) {
        Event event = RestProvider.gson.fromJson("{\"type\":\"DiscussionEvent\",\"repo\":{\"name\":\"a/b\"},"
                + "\"payload\":{\"action\":\"created\",\"discussion\":" + discussion + "}}", Event.class);
        new FeedsPresenter().onItemClick(0, new View(activity), event);
    }

    private void assertOpened(String url) {
        Intent intent = Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals("browser", intent.getPackage());
        assertEquals(url, intent.getDataString());
    }
}

package com.fastaccess.provider.rest;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;

import com.fastaccess.data.dao.model.Notification;
import com.fastaccess.data.service.NotificationService;
import com.fastaccess.provider.rest.converters.GithubResponseConverter;
import com.fastaccess.provider.scheme.SchemeParser;
import com.google.gson.JsonObject;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowPackageManager;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import retrofit2.Retrofit;
import retrofit2.adapter.rxjava2.RxJava2CallAdapterFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DiscussionUrlLoaderTest {

    private static final String LATEST = "{\"number\":9,\"title\":\"Other\",\"html_url\":\"https://github.com/a/b/discussions/9\"},"
            + "{\"number\":7,\"title\":\"A \\\"title\\\"\",\"html_url\":\"https://github.com/a/b/discussions/7\"}";

    private Request request;

    @Test public void findsTheDiscussion() throws Exception {
        assertEquals("https://github.com/a/b/discussions/7", load("https://api.github.com/", 200,
                "{\"data\":{\"repository\":{\"discussions\":{\"nodes\":[" + LATEST + "]}},\"search\":{\"nodes\":[]}}}"));
        assertEquals("https://api.github.com/graphql", request.url().toString());

        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        JsonObject body = RestProvider.gson.fromJson(buffer.readUtf8(), JsonObject.class);
        assertEquals(DiscussionUrlLoader.QUERY, body.get("query").getAsString());
        assertEquals("repo:a/b in:title \"A  title \"", body.getAsJsonObject("variables").get("search").getAsString());
    }

    @Test public void findsAnOldDiscussionWithTheSearch() {
        assertEquals("https://github.com/a/b/discussions/7", load("https://example.com/api/v3/", 200,
                "{\"data\":{\"repository\":null,\"search\":{\"nodes\":[{}," + LATEST + "]}},\"errors\":[{\"message\":\"No access\"}]}"));
        assertEquals("https://example.com/api/graphql", request.url().toString());
    }

    @Test public void fallsBackToTheDiscussionsOfTheRepository() {
        String discussions = "https://github.com/a/b/discussions";
        assertEquals(discussions, load("https://api.github.com/", 200, "{\"data\":{\"repository\":{\"discussions\":{\"nodes\":[]}}}}"));
        assertEquals(discussions, load("https://api.github.com/", 200, "{\"data\":null,\"errors\":[{\"message\":\"Error\"}]}"));
        assertEquals(discussions, load("https://api.github.com/", 403, "{\"message\":\"Forbidden\"}"));
    }

    @Test public void onlyLooksForDiscussionsWithoutLink() {
        assertTrue(DiscussionUrlLoader.needsUrl(thread("Discussion", null)));
        assertFalse(DiscussionUrlLoader.needsUrl(thread("Discussion", "https://github.com/a/b/discussions/7")));
        assertFalse(DiscussionUrlLoader.needsUrl(thread("CheckSuite", null)));
    }

    /**
     * Like a notification of the system does, which has no activity.
     */
    @Test public void letsTheUserChooseABrowser() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        ShadowPackageManager packageManager = Shadows.shadowOf(context.getPackageManager());
        for (String name : new String[]{"first", "second"}) {
            ComponentName browser = new ComponentName(name, name + ".Main");
            packageManager.addActivityIfNotPresent(browser).exported = true;
            IntentFilter filter = new IntentFilter(Intent.ACTION_VIEW);
            filter.addCategory(Intent.CATEGORY_DEFAULT);
            filter.addDataScheme("https");
            packageManager.addIntentFilterForActivity(browser, filter);
        }
        SchemeParser.launchUri(context, Uri.parse("https://github.com/a/b/discussions/7"), true, true);
        Intent intent = Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
        assertNotNull(intent);
        assertEquals(Intent.ACTION_CHOOSER, intent.getAction());
        assertTrue((intent.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
    }

    private String load(String baseUrl, int code, String json) {
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            request = chain.request();
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("")
                    .body(ResponseBody.create(MediaType.parse("application/json"), json)).build();
        }).build();
        NotificationService service = new Retrofit.Builder().baseUrl(baseUrl).client(client)
                .addConverterFactory(new GithubResponseConverter(RestProvider.gson))
                .addCallAdapterFactory(RxJava2CallAdapterFactory.create())
                .build().create(NotificationService.class);
        return DiscussionUrlLoader.load(service, thread("Discussion", null)).blockingFirst();
    }

    private static Notification thread(String type, String url) {
        return RestProvider.gson.fromJson("{\"id\":\"1\",\"repository\":{\"full_name\":\"a/b\",\"html_url\":\"https://github.com/a/b\"},"
                + "\"subject\":{\"title\":\"A \\\"title\\\"\",\"url\":" + (url == null ? null : "\"" + url + "\"")
                + ",\"type\":\"" + type + "\"}}", Notification.class);
    }
}

package com.fastaccess.data.dao.model;

import com.fastaccess.App;
import com.fastaccess.provider.rest.RestProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import io.reactivex.disposables.Disposable;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EventTest {

    @Test public void replacesTheSavedFeed() throws Exception {
        Login login = new Login();
        login.setId(1);
        login.setLogin("octocat");
        login.setToken("token");
        login.setIsLoggedIn(true);
        App.getInstance().getDataStore().toBlocking().insert(login);

        save(Arrays.asList(event(1, "01"), event(2, "02")));
        assertEquals(Arrays.asList(2L, 1L), savedIds());

        save(Arrays.asList(event(3, "03"), event(2, "02")));
        assertEquals(Arrays.asList(3L, 2L), savedIds());

        save(Collections.emptyList());
        assertEquals(Collections.emptyList(), savedIds());
    }

    private static void save(List<Event> events) throws Exception {
        Disposable disposable = Event.save(events);
        for (int i = 0; i < 500 && !disposable.isDisposed(); i++) {
            Thread.sleep(10);
            ShadowLooper.idleMainLooper();
        }
        assertEquals(true, disposable.isDisposed());
    }

    private static List<Long> savedIds() {
        List<Long> ids = new ArrayList<>();
        for (Event event : App.getInstance().getDataStore().toBlocking().select(Event.class)
                .where(Event.LOGIN.eq("octocat")).orderBy(Event.CREATED_AT.desc()).get().toList()) {
            assertEquals("main", event.getPayload().getRef());
            assertEquals("a/b", event.getRepo().getName());
            ids.add(event.getId());
        }
        return ids;
    }

    private static Event event(long id, String day) {
        return RestProvider.gson.fromJson("{\"id\":\"" + id + "\",\"type\":\"PushEvent\",\"repo\":{\"name\":\"a/b\"},"
                + "\"created_at\":\"2026-12-" + day + "T08:00:00Z\",\"payload\":{\"ref\":\"main\"}}", Event.class);
    }
}

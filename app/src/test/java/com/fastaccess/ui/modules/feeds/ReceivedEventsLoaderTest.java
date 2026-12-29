package com.fastaccess.ui.modules.feeds;

import com.fastaccess.data.dao.Pageable;
import com.fastaccess.data.dao.model.Event;
import com.fastaccess.data.dao.model.User;
import com.fastaccess.data.dao.types.EventsType;
import com.fastaccess.data.service.UserRestService;

import org.junit.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import io.reactivex.Observable;

import static org.junit.Assert.assertEquals;

public class ReceivedEventsLoaderTest {

    private final List<List<User>> following = new ArrayList<>();
    private final List<List<Event>> events = new ArrayList<>();
    private final List<Integer> requestedPages = new ArrayList<>();
    private boolean followingFails;

    private final UserRestService service = (UserRestService) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class[]{UserRestService.class}, (proxy, method, args) -> {
                int page = (int) args[1];
                if (method.getName().equals("getFollowing")) {
                    return followingFails ? Observable.error(new IOException()) : Observable.just(page(following, page));
                }
                requestedPages.add(page);
                return Observable.just(page(events, page));
            });
    private final ReceivedEventsLoader loader = new ReceivedEventsLoader();

    @Test public void leavesOutStarsAndForksOfOthers() {
        following.add(Collections.singletonList(user("friend")));
        following.add(Collections.singletonList(user("Second")));
        Event star = event(EventsType.WatchEvent, "Friend"), fork = event(EventsType.ForkEvent, "second"),
                own = event(EventsType.WatchEvent, "me"), push = event(EventsType.PushEvent, "stranger");
        events.add(Arrays.asList(star, event(EventsType.WatchEvent, "stranger"), fork, event(EventsType.ForkEvent, "stranger"), own, push));

        assertSameEvents(Arrays.asList(star, fork, own, push), load(1).getItems());
    }

    @Test public void showsEverythingWhenFollowingIsUnknown() {
        followingFails = true;
        events.add(events(EventsType.WatchEvent, "stranger", 5));

        assertEquals(5, load(1).getItems().size());
    }

    @Test public void goesOnUntilThereAreEnoughEvents() {
        following.add(Collections.emptyList());
        events.add(events(EventsType.WatchEvent, "stranger", 100));
        events.add(events(EventsType.PushEvent, "stranger", ReceivedEventsLoader.MIN_EVENTS));
        events.add(events(EventsType.PushEvent, "stranger", 1));

        assertEquals(ReceivedEventsLoader.MIN_EVENTS, load(1).getItems().size());
        assertEquals(2, loader.getLoadedPage());
        assertEquals(1, load(3).getItems().size());
        assertEquals(Arrays.asList(1, 2, 3), requestedPages);
    }

    @Test public void stopsAtTheLastPage() {
        following.add(Collections.emptyList());
        events.add(events(EventsType.WatchEvent, "stranger", 100));
        events.add(events(EventsType.ForkEvent, "stranger", 100));

        Pageable<Event> response = load(1);
        assertEquals(0, response.getItems().size());
        assertEquals(0, response.getLast());
        assertEquals(Arrays.asList(1, 2), requestedPages);
    }

    private Pageable<Event> load(int page) {
        return loader.load(service, "Me", page).blockingFirst();
    }

    private static void assertSameEvents(List<Event> expected, List<Event> actual) {
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            assertEquals(expected.get(i).getType(), actual.get(i).getType());
            assertEquals(expected.get(i).getActor().getLogin(), actual.get(i).getActor().getLogin());
        }
    }

    /**
     * Like GitHub, which leaves out "next" and "last" on the last page.
     */
    private static <M extends android.os.Parcelable> Pageable<M> page(List<List<M>> pages, int page) {
        Pageable<M> response = new Pageable<>();
        response.setItems(pages.get(page - 1));
        if (page < pages.size()) {
            response.setNext(page + 1);
            response.setLast(pages.size());
        }
        return response;
    }

    private static List<Event> events(EventsType type, String login, int count) {
        List<Event> events = new ArrayList<>();
        for (int i = 0; i < count; i++) events.add(event(type, login));
        return events;
    }

    private static Event event(EventsType type, String login) {
        Event event = new Event();
        event.setType(type);
        event.setActor(user(login));
        return event;
    }

    private static User user(String login) {
        User user = new User();
        user.setLogin(login);
        return user;
    }
}

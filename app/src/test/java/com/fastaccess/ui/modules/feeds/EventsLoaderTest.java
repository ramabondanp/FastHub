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
import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import io.reactivex.Observable;

import static org.junit.Assert.assertEquals;

public class EventsLoaderTest {

    private final List<List<User>> following = new ArrayList<>();
    private final List<List<Event>> events = new ArrayList<>();
    private final List<Integer> requestedPages = Collections.synchronizedList(new ArrayList<>());
    private boolean followingFails;
    private static long nextId = 1;

    private final UserRestService service = (UserRestService) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class[]{UserRestService.class}, (proxy, method, args) -> {
                int page = (int) args[1];
                if (method.getName().equals("getFollowing")) {
                    return followingFails ? Observable.error(new IOException()) : Observable.just(page(following, page));
                }
                requestedPages.add(page);
                if (page <= events.size() && events.get(page - 1) == null) return Observable.error(new IOException());
                return Observable.just(page(events, page));
            });
    private final EventsLoader loader = new EventsLoader();

    @Test public void leavesOutStarsAndForksOfOthers() {
        following.add(Collections.singletonList(user("friend")));
        following.add(Collections.singletonList(user("Second")));
        Event star = event(EventsType.WatchEvent, "Friend"), fork = event(EventsType.ForkEvent, "second"),
                own = event(EventsType.WatchEvent, "me"), push = event(EventsType.PushEvent, "stranger");
        events.add(Arrays.asList(star, event(EventsType.WatchEvent, "stranger"), fork, event(EventsType.ForkEvent, "stranger"), own, push));

        assertSameEvents(Arrays.asList(star, fork, own, push), load());
    }

    @Test public void showsEverythingWhenFollowingIsUnknown() {
        followingFails = true;
        events.add(events(EventsType.WatchEvent, "stranger", 5));

        assertEquals(5, load().size());
    }

    @Test public void sortsAllPagesTogether() {
        following.add(Collections.emptyList());
        Event first = event(EventsType.PushEvent, "a"), second = event(EventsType.PushEvent, "b"),
                third = event(EventsType.PushEvent, "c"), fourth = event(EventsType.PushEvent, "d");
        first.setCreatedAt(new Date(4000));
        second.setCreatedAt(new Date(3000));
        third.setCreatedAt(new Date(2000));
        fourth.setCreatedAt(new Date(1000));
        events.add(Arrays.asList(first, fourth));
        events.add(Arrays.asList(fourth, second)); // moved to the next page meanwhile
        events.add(Collections.singletonList(third));

        assertSameEvents(Arrays.asList(first, second, third, fourth), load());
        Collections.sort(requestedPages);
        assertEquals(Arrays.asList(1, 2, 3), requestedPages);
    }

    @Test public void keepsLoadedEventsWhenALaterPageFails() {
        following.add(Collections.emptyList());
        events.add(events(EventsType.PushEvent, "stranger", 5));
        events.add(null);

        assertEquals(5, load().size());
    }

    @Test(timeout = 10000) public void requestsThePagesAtTheSameTime() {
        CountDownLatch requests = new CountDownLatch(3);
        assertEquals(0, loader.load(page -> {
            requests.countDown();
            requests.await(); // only goes on once all pages are requested
            return Observable.just(new Pageable<>());
        }).blockingFirst().size());
    }

    @Test(expected = RuntimeException.class) public void failsWhenTheFirstPageFails() {
        following.add(Collections.emptyList());
        events.add(null);
        load();
    }

    @Test public void sortsNewestFirstAndUndatedLast() {
        Event old = dated(new Date(1000)), undated = dated(null), recent = dated(new Date(3000)), middle = dated(new Date(2000));
        List<Event> events = new ArrayList<>(Arrays.asList(old, undated, recent, middle));
        EventsLoader.sortByDate(events);
        assertEquals(new Date(3000), events.get(0).getCreatedAt());
        assertEquals(new Date(2000), events.get(1).getCreatedAt());
        assertEquals(new Date(1000), events.get(2).getCreatedAt());
        assertEquals(null, events.get(3).getCreatedAt());
    }

    private static Event dated(Date date) {
        Event event = event(EventsType.PushEvent, "a");
        event.setCreatedAt(date);
        return event;
    }

    private List<Event> load() {
        return loader.loadReceived(service, "Me").blockingFirst();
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
        response.setItems(page <= pages.size() ? pages.get(page - 1) : Collections.emptyList());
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
        event.setId(nextId++);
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

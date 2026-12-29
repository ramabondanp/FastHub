package com.fastaccess.ui.modules.feeds;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fastaccess.data.dao.Pageable;
import com.fastaccess.data.dao.model.Event;
import com.fastaccess.data.dao.model.User;
import com.fastaccess.data.dao.types.EventsType;
import com.fastaccess.data.service.UserRestService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import io.reactivex.Observable;
import io.reactivex.functions.Function;
import io.reactivex.schedulers.Schedulers;

/**
 * Loads all pages of a feed at once. GitHub doesn't return events in chronological order and has no option to sort them, so a later
 * page can have newer events than the one before. It never returns more than 300 events.
 */
class EventsLoader {

    /**
     * Lower case logins, including the user's own. Empty when unknown, in which case nothing is left out.
     */
    @NonNull private volatile Set<String> following = Collections.emptySet();

    /**
     * Newest first.
     */
    @NonNull Observable<List<Event>> load(@NonNull Function<Integer, Observable<Pageable<Event>>> service) {
        return loadPage(service, 1, new ArrayList<>(), new HashSet<>()).map(events -> {
            sortByDate(events);
            return events;
        });
    }

    /**
     * Leaves out the stars and forks of people the user doesn't follow. GitHub sends those for every watched repository.
     */
    @NonNull Observable<List<Event>> loadReceived(@NonNull UserRestService service, @NonNull String login) {
        Set<String> logins = new HashSet<>();
        logins.add(toKey(login));
        return Observable.zip(
                loadFollowing(service, login, 1, logins).onErrorReturnItem(following).subscribeOn(Schedulers.io()),
                load(page -> service.getReceivedEvents(login, page)).subscribeOn(Schedulers.io()),
                (result, events) -> {
                    following = result;
                    List<Event> shown = new ArrayList<>();
                    for (Event event : events) {
                        if (isShown(event)) shown.add(event);
                    }
                    return shown;
                });
    }

    @NonNull private static Observable<List<Event>> loadPage(@NonNull Function<Integer, Observable<Pageable<Event>>> service, int page,
                                                             @NonNull List<Event> events, @NonNull Set<Long> ids) {
        return Observable.defer(() -> service.apply(page)).flatMap(response -> {
            if (response.getItems() != null) {
                for (Event event : response.getItems()) {
                    // New events move the older ones to the next page, which then come twice.
                    if (ids.add(event.getId())) events.add(event);
                }
            }
            if (response.getNext() <= page) return Observable.just(events);
            return loadPage(service, response.getNext(), events, ids).onErrorReturnItem(events);
        });
    }

    @NonNull private static Observable<Set<String>> loadFollowing(@NonNull UserRestService service, @NonNull String login, int page,
                                                                  @NonNull Set<String> logins) {
        return service.getFollowing(login, page, 100).flatMap(response -> {
            if (response.getItems() != null) {
                for (User user : response.getItems()) logins.add(toKey(user.getLogin()));
            }
            return response.getNext() > page ? loadFollowing(service, login, response.getNext(), logins) : Observable.just(logins);
        });
    }

    static void sortByDate(@NonNull List<Event> events) {
        Collections.sort(events, (a, b) -> {
            if (a.getCreatedAt() == null || b.getCreatedAt() == null) {
                return Boolean.compare(a.getCreatedAt() == null, b.getCreatedAt() == null);
            }
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });
    }

    private boolean isShown(@NonNull Event event) {
        if (event.getType() != EventsType.WatchEvent && event.getType() != EventsType.ForkEvent) return true;
        return following.isEmpty() || event.getActor() == null || following.contains(toKey(event.getActor().getLogin()));
    }

    @NonNull private static String toKey(@Nullable String login) {
        return login == null ? "" : login.toLowerCase(Locale.ROOT);
    }
}

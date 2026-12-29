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

/**
 * Loads the received events without the stars and forks of people the user doesn't follow. GitHub sends those for every watched
 * repository and has no option to leave them out.
 */
class ReceivedEventsLoader {

    /**
     * Enough to fill the screen, as the next page is only requested on scroll.
     */
    static final int MIN_EVENTS = 30;

    /**
     * Lower case logins, including the user's own. Empty when unknown, in which case nothing is left out.
     */
    @NonNull private volatile Set<String> following = Collections.emptySet();
    private volatile int loadedPage;

    /**
     * Goes on to the following pages until there are enough events to show.
     */
    @NonNull Observable<Pageable<Event>> load(@NonNull UserRestService service, @NonNull String login, int page) {
        if (page > 1) return loadEvents(service, login, page, new ArrayList<>());
        Set<String> logins = new HashSet<>();
        logins.add(toKey(login));
        return loadFollowing(service, login, 1, logins)
                .onErrorReturnItem(following)
                .flatMap(result -> {
                    following = result;
                    return loadEvents(service, login, page, new ArrayList<>());
                });
    }

    /**
     * The last page that was loaded, which can be later than the requested one.
     */
    int getLoadedPage() {
        return loadedPage;
    }

    @NonNull private Observable<Set<String>> loadFollowing(@NonNull UserRestService service, @NonNull String login, int page,
                                                           @NonNull Set<String> logins) {
        return service.getFollowing(login, page, 100).flatMap(response -> {
            if (response.getItems() != null) {
                for (User user : response.getItems()) logins.add(toKey(user.getLogin()));
            }
            return response.getNext() > page ? loadFollowing(service, login, response.getNext(), logins) : Observable.just(logins);
        });
    }

    @NonNull private Observable<Pageable<Event>> loadEvents(@NonNull UserRestService service, @NonNull String login, int page,
                                                            @NonNull List<Event> events) {
        return service.getReceivedEvents(login, page).flatMap(response -> {
            if (response.getItems() != null) {
                for (Event event : response.getItems()) {
                    if (isShown(event)) events.add(event);
                }
            }
            if (events.size() < MIN_EVENTS && response.getNext() > page) {
                return loadEvents(service, login, response.getNext(), events);
            }
            loadedPage = page;
            response.setItems(events);
            return Observable.just(response);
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

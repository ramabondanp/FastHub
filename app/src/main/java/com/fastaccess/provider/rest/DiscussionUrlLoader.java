package com.fastaccess.provider.rest;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.fastaccess.data.dao.DiscussionModel;
import com.fastaccess.data.dao.DiscussionsResponseModel;
import com.fastaccess.data.dao.model.Notification;
import com.fastaccess.data.dao.types.NotificationType;
import com.fastaccess.data.service.NotificationService;
import com.fastaccess.helper.InputHelper;
import com.fastaccess.helper.PrefGetter;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import io.reactivex.Observable;

/**
 * Notifications about discussions come without a link, only with the title. This looks for the discussion in the repository.
 */
public class DiscussionUrlLoader {

    public static final String QUERY = "query($owner: String!, $name: String!, $search: String!) {"
            + " repository(owner: $owner, name: $name) {"
            + " discussions(first: 50, orderBy: {field: UPDATED_AT, direction: DESC}) { nodes { number title html_url: url } } }"
            + " search(query: $search, type: DISCUSSION, first: 20) { nodes { ... on Discussion { number title html_url: url } } } }";

    private static final int TIMEOUT_SECONDS = 15;

    private DiscussionUrlLoader() {}

    public static boolean needsUrl(@NonNull Notification thread) {
        return thread.getSubject() != null && thread.getSubject().getType() == NotificationType.Discussion
                && InputHelper.isEmpty(thread.getSubject().getUrl())
                && thread.getRepository() != null && !InputHelper.isEmpty(thread.getRepository().getFullName());
    }

    /**
     * Emits the link of the discussions of the repository when the discussion can not be found.
     */
    @NonNull public static Observable<String> load(@NonNull Notification thread) {
        return load(RestProvider.getNotificationService(PrefGetter.isEnterprise()), thread);
    }

    @VisibleForTesting @NonNull static Observable<String> load(@NonNull NotificationService service, @NonNull Notification thread) {
        String repository = thread.getRepository().getFullName();
        String title = InputHelper.toString(thread.getSubject().getTitle());
        String repositoryUrl = thread.getRepository().getHtmlUrl();
        String discussionsUrl = (InputHelper.isEmpty(repositoryUrl) ? "https://github.com/" + repository : repositoryUrl) + "/discussions";
        String[] names = repository.split("/");
        if (names.length != 2) return Observable.just(discussionsUrl);

        Map<String, Object> variables = new HashMap<>();
        variables.put("owner", names[0]);
        variables.put("name", names[1]);
        variables.put("search", "repo:" + repository + " in:title \"" + title.replaceAll("[\"\\\\]", " ") + "\"");
        Map<String, Object> body = new HashMap<>();
        body.put("query", QUERY);
        body.put("variables", variables);
        return service.findDiscussions(body)
                .timeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .map(response -> getUrl(response, title, discussionsUrl))
                .onErrorReturnItem(discussionsUrl);
    }

    @NonNull private static String getUrl(@NonNull DiscussionsResponseModel response, @NonNull String title, @NonNull String discussionsUrl) {
        for (DiscussionModel discussion : response.getDiscussions()) {
            if (title.trim().equals(InputHelper.toString(discussion.getTitle()).trim()) && !InputHelper.isEmpty(discussion.getHtmlUrl())) {
                return discussion.getHtmlUrl();
            }
        }
        return discussionsUrl;
    }
}

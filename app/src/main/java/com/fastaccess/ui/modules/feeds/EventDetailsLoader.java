package com.fastaccess.ui.modules.feeds;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.collection.LruCache;

import com.fastaccess.data.dao.GitCommitModel;
import com.fastaccess.data.dao.PayloadModel;
import com.fastaccess.data.dao.model.Commit;
import com.fastaccess.data.dao.model.Event;
import com.fastaccess.data.dao.types.EventsType;
import com.fastaccess.data.service.IssueService;
import com.fastaccess.data.service.RepoService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.reactivex.Observable;

/**
 * Loads the commits of a push and the title of a pull request, as GitHub no longer sends them with the events.
 */
class EventDetailsLoader {

    static final int MAX_COMMITS = 30;
    private static final String NO_COMMIT = "0000000000000000000000000000000000000000";

    private final LruCache<String, Object> cache = new LruCache<>(500);
    private final Map<String, Observable<Object>> loading = new HashMap<>();

    static boolean isMissingDetails(@NonNull Event event) {
        PayloadModel payload = event.getPayload();
        if (payload == null || event.getRepo() == null || event.getRepo().getName() == null || !event.getRepo().getName().contains("/")) {
            return false;
        }
        if (event.getType() == EventsType.PushEvent) {
            return payload.getHead() != null && !NO_COMMIT.equals(payload.getHead())
                    && (payload.getCommits() == null || payload.getCommits().isEmpty());
        } else if (event.getType() == EventsType.PullRequestEvent || event.getType() == EventsType.PullRequestReviewEvent) {
            return payload.getPullRequest() != null && payload.getPullRequest().getTitle() == null && payload.getComment() == null;
        }
        return false;
    }

    /**
     * Fills in the details if they were loaded before.
     */
    boolean fillFromCache(@NonNull Event event) {
        Object details = cache.get(getKey(event));
        if (details == null) return false;
        fill(event, details);
        return true;
    }

    /**
     * The details, which {@link #fill} adds to the event. Events with the same details share one request.
     */
    @NonNull Observable<Object> load(@NonNull RepoService repoService, @NonNull IssueService issueService, @NonNull Event event) {
        String key = getKey(event);
        synchronized (loading) {
            Object details = cache.get(key);
            if (details != null) return Observable.just(details);
            Observable<Object> request = loading.get(key);
            if (request == null) {
                request = request(repoService, issueService, event)
                        .doOnNext(result -> cache.put(key, result))
                        .doFinally(() -> {
                            synchronized (loading) {
                                loading.remove(key);
                            }
                        })
                        .replay(1)
                        .refCount();
                loading.put(key, request);
            }
            return request;
        }
    }

    @NonNull private static Observable<Object> request(@NonNull RepoService repoService, @NonNull IssueService issueService, @NonNull Event event) {
        String[] repo = event.getRepo().getName().split("/");
        PayloadModel payload = event.getPayload();
        Observable<?> details;
        if (event.getType() == EventsType.PushEvent) {
            details = loadPush(repoService, repo[0], repo[1], payload.getBefore(), payload.getHead());
        } else {
            details = issueService.getIssue(repo[0], repo[1], payload.getPullRequest().getNumber())
                    .filter(issue -> issue.getTitle() != null)
                    .map(issue -> issue.getTitle());
        }
        return details.cast(Object.class);
    }

    static void fill(@NonNull Event event, @NonNull Object details) {
        PayloadModel payload = event.getPayload();
        if (details instanceof Push) {
            payload.setCommits(((Push) details).commits);
            payload.setSize(((Push) details).size);
        } else {
            payload.getPullRequest().setTitle((String) details);
        }
    }

    @NonNull private static String getKey(@NonNull Event event) {
        PayloadModel payload = event.getPayload();
        String details = event.getType() == EventsType.PushEvent ? payload.getBefore() + "..." + payload.getHead()
                                                                 : "#" + payload.getPullRequest().getNumber();
        return event.getRepo().getUrl() + " " + event.getRepo().getName() + " " + details;
    }

    @NonNull private static Observable<Push> loadPush(@NonNull RepoService service, @NonNull String owner, @NonNull String repo,
                                                      @Nullable String before, @NonNull String head) {
        // Comparing the commits would send all changes along.
        return service.getLatestCommits(owner, repo, head, MAX_COMMITS).flatMap(response -> {
            List<Commit> commits = response.getItems();
            if (commits == null || commits.isEmpty()) return Observable.empty();
            Push onlyHead = new Push(commits.subList(0, 1), 0);
            if (before == null || NO_COMMIT.equals(before)) return Observable.just(onlyHead);
            List<Commit> pushed = getCommitsSince(commits, before);
            if (pushed != null) return Observable.just(new Push(pushed, pushed.size()));
            // A force push or a large one. The changes are only on the first page.
            return service.compareCommits(owner, repo, before, head, 1, 2)
                    .map(comparison -> {
                        int total = comparison.getTotalCommits();
                        if (total == 0) return onlyHead;
                        Commit base = comparison.getMergeBaseCommit();
                        List<Commit> added = base == null ? null : getCommitsSince(commits, base.getSha());
                        return new Push(added != null ? added : commits.subList(0, Math.min(total, commits.size())), total);
                    })
                    .onErrorReturnItem(onlyHead);
        });
    }

    /**
     * The commits, newest first, that are neither the given one nor its ancestors. Null when the given one isn't in the list.
     */
    @Nullable private static List<Commit> getCommitsSince(@NonNull List<Commit> commits, @Nullable String sha) {
        Set<String> old = new HashSet<>();
        old.add(sha);
        boolean isFound = false;
        for (Commit commit : commits) {
            if (commit.getSha().equals(sha)) isFound = true;
        }
        if (!isFound) return null;
        int previousSize;
        do { // the dates can be out of order
            previousSize = old.size();
            for (Commit commit : commits) {
                if (!old.contains(commit.getSha()) || commit.getParents() == null) continue;
                for (Commit parent : commit.getParents()) old.add(parent.getSha());
            }
        } while (old.size() > previousSize);
        List<Commit> added = new ArrayList<>();
        for (Commit commit : commits) {
            if (!old.contains(commit.getSha())) added.add(commit);
        }
        return added.isEmpty() ? null : added;
    }

    private static class Push {
        private final List<GitCommitModel> commits = new ArrayList<>();
        /**
         * 0 when unknown.
         */
        private final int size;

        private Push(@NonNull List<Commit> commits, int size) {
            this.size = size;
            for (Commit commit : commits) {
                GitCommitModel model = new GitCommitModel();
                model.setSha(commit.getSha());
                model.setUrl(commit.getUrl());
                model.setMessage(commit.getGitCommit() != null ? commit.getGitCommit().getMessage() : null);
                this.commits.add(model);
            }
        }
    }
}

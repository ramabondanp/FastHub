package com.fastaccess.ui.modules.feeds;

import com.fastaccess.data.dao.CommitComparisonModel;
import com.fastaccess.data.dao.GitCommitModel;
import com.fastaccess.data.dao.Pageable;
import com.fastaccess.data.dao.model.Commit;
import com.fastaccess.data.dao.model.Event;
import com.fastaccess.data.dao.model.Issue;
import com.fastaccess.data.service.IssueService;
import com.fastaccess.data.service.RepoService;
import com.fastaccess.provider.rest.RestProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.reactivex.Observable;
import io.reactivex.observers.TestObserver;
import io.reactivex.subjects.PublishSubject;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EventDetailsLoaderTest {

    private static final String NO_COMMIT = "0000000000000000000000000000000000000000";

    private final Pageable<Commit> latestCommits = new Pageable<>();
    private CommitComparisonModel comparison;
    private int requests;

    private final RepoService repoService = (RepoService) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class[]{RepoService.class}, (proxy, method, args) -> {
                requests++;
                return Observable.just(method.getName().equals("compareCommits") ? comparison : latestCommits);
            });
    private final IssueService issueService = (IssueService) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class[]{IssueService.class}, (proxy, method, args) -> {
                requests++;
                assertEquals(Arrays.asList("a", "b", 7), Arrays.asList(args));
                Issue issue = new Issue();
                issue.setTitle("Title");
                return Observable.just(issue);
            });
    private final EventDetailsLoader loader = new EventDetailsLoader();

    @Test public void showsThePushedCommits() {
        latestCommits.setItems(Arrays.asList(commit("d", "c"), commit("c", "b"), commit("b", "a"), commit("a")));

        assertPush(push("b", "d"), 2, "d", "c");
        assertEquals(1, requests);
    }

    @Test public void leavesOutTheOldCommitsOfAMerge() {
        // "old" is from before the push, but newer than the merged "new".
        latestCommits.setItems(Arrays.asList(commit("merge", "before", "new"), commit("before", "old"), commit("old", "base"),
                commit("new", "base"), commit("base")));

        assertPush(push("before", "merge"), 2, "merge", "new");
    }

    @Test public void comparesAForcePush() {
        latestCommits.setItems(Arrays.asList(commit("amended", "a"), commit("a")));
        comparison = comparison(1, "a");

        assertPush(push("replaced", "amended"), 1, "amended");
        assertEquals(2, requests);
    }

    @Test public void countsALargePush() {
        latestCommits.setItems(Arrays.asList(commit("z", "y"), commit("y", "x")));
        comparison = comparison(80, "a");

        assertPush(push("a", "z"), 80, "z", "y");
    }

    @Test public void onlyShowsTheLatestCommitOfANewBranch() {
        latestCommits.setItems(Arrays.asList(commit("b", "a"), commit("a")));

        assertPush(push(NO_COMMIT, "b"), 0, "b");
        assertFalse(EventDetailsLoader.isMissingDetails(push("b", NO_COMMIT)));
    }

    @Test public void loadsTheTitleOfAPullRequestOnce() {
        Event event = event("PullRequestEvent", "{\"action\":\"assigned\",\"pull_request\":{\"number\":7}}");
        load(event);
        assertEquals("Title", event.getPayload().getPullRequest().getTitle());

        Event review = event("PullRequestReviewEvent", "{\"pull_request\":{\"number\":7},\"review\":{}}");
        assertTrue(EventDetailsLoader.isMissingDetails(review));
        assertTrue(loader.fillFromCache(review));
        assertEquals("Title", review.getPayload().getPullRequest().getTitle());
        assertEquals(1, requests);
    }

    @Test public void sharesTheRequestForTheSamePullRequest() {
        PublishSubject<Issue> response = PublishSubject.create();
        IssueService slowService = (IssueService) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{IssueService.class},
                (proxy, method, args) -> {
                    requests++;
                    return response;
                });
        String payload = "{\"action\":\"closed\",\"pull_request\":{\"number\":7}}";
        TestObserver<Object> first = loader.load(repoService, slowService, event("PullRequestEvent", payload)).test();
        TestObserver<Object> second = loader.load(repoService, slowService, event("PullRequestEvent", payload)).test();
        first.dispose(); // scrolled past, the other one is still shown
        Issue issue = new Issue();
        issue.setTitle("Title");
        response.onNext(issue);
        response.onComplete();
        second.assertResult("Title");
        loader.load(repoService, slowService, event("PullRequestEvent", payload)).test().assertResult("Title");
        assertEquals(1, requests);
    }

    @Test public void triesAgainAfterAnError() {
        IssueService failingService = (IssueService) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{IssueService.class},
                (proxy, method, args) -> Observable.error(new IOException()));
        Event event = event("PullRequestEvent", "{\"action\":\"closed\",\"pull_request\":{\"number\":7}}");
        loader.load(repoService, failingService, event).test().assertError(IOException.class);
        load(event);
        assertEquals("Title", event.getPayload().getPullRequest().getTitle());
    }

    private void assertPush(Event event, int size, String... shas) {
        load(event);
        List<String> actual = new ArrayList<>();
        for (GitCommitModel commit : event.getPayload().getCommits()) actual.add(commit.getSha());
        assertEquals(Arrays.asList(shas), actual);
        assertEquals(size, event.getPayload().getSize());
    }

    private void load(Event event) {
        assertTrue(EventDetailsLoader.isMissingDetails(event));
        EventDetailsLoader.fill(event, loader.load(repoService, issueService, event).blockingFirst());
        assertFalse(EventDetailsLoader.isMissingDetails(event));
    }

    private static Event push(String before, String head) {
        return event("PushEvent", "{\"ref\":\"refs/heads/main\",\"before\":\"" + before + "\",\"head\":\"" + head + "\"}");
    }

    private static Event event(String type, String payload) {
        return RestProvider.gson.fromJson("{\"type\":\"" + type + "\",\"repo\":{\"name\":\"a/b\"},\"payload\":" + payload + "}", Event.class);
    }

    private static Commit commit(String sha, String... parents) {
        List<String> parentObjects = new ArrayList<>();
        for (String parent : parents) parentObjects.add("{\"sha\":\"" + parent + "\"}");
        return RestProvider.gson.fromJson("{\"sha\":\"" + sha + "\",\"commit\":{\"message\":\"m\"},\"parents\":" + parentObjects + "}", Commit.class);
    }

    private static CommitComparisonModel comparison(int total, String mergeBase) {
        return RestProvider.gson.fromJson("{\"total_commits\":" + total + ",\"merge_base_commit\":{\"sha\":\"" + mergeBase + "\"}}",
                CommitComparisonModel.class);
    }
}

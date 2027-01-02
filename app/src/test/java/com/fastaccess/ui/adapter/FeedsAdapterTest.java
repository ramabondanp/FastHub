package com.fastaccess.ui.adapter;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.fastaccess.R;
import com.fastaccess.data.dao.model.Event;
import com.fastaccess.provider.rest.RestProvider;
import com.fastaccess.ui.adapter.viewholder.FeedsViewHolder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedsAdapterTest {

    @Test public void bindsPullRequestReviewWithoutComment() {
        // GitHub sends a "review" for this event, not a "comment".
        FeedsViewHolder holder = bind("{\"type\":\"PullRequestReviewEvent\",\"actor\":{\"login\":\"octocat\"},"
                + "\"repo\":{\"name\":\"a/b\"},\"created_at\":\"2026-12-29T08:00:00Z\","
                + "\"payload\":{\"action\":\"created\",\"pull_request\":{\"number\":7},\"review\":{\"state\":\"approved\"}}}");

        TextView title = holder.itemView.findViewById(R.id.title);
        assertEquals("octocat reviewed pull request in a/b#7", title.getText().toString());
        assertEquals(View.GONE, holder.itemView.findViewById(R.id.description).getVisibility());
    }

    @Test public void bindsDiscussion() {
        FeedsViewHolder holder = bind("{\"type\":\"DiscussionEvent\",\"actor\":{\"login\":\"octocat\"},\"repo\":{\"name\":\"a/b\"},"
                + "\"created_at\":\"2026-12-29T08:00:00Z\",\"payload\":{\"action\":\"created\","
                + "\"discussion\":{\"number\":7,\"title\":\"Title\"}}}");

        assertEquals("octocat created discussion a/b#7", ((TextView) holder.itemView.findViewById(R.id.title)).getText().toString());
        assertEquals("Title", ((TextView) holder.itemView.findViewById(R.id.description)).getText().toString());
    }

    @Test public void updatesItemsAroundTheKnownOnes() {
        FeedsAdapter adapter = new FeedsAdapter(new ArrayList<>(Arrays.asList(event(2), event(1))));
        List<String> changes = new ArrayList<>();
        adapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override public void onChanged() {
                changes.add("all");
            }

            @Override public void onItemRangeInserted(int start, int count) {
                changes.add("+" + start + ":" + count);
            }

            @Override public void onItemRangeRemoved(int start, int count) {
                changes.add("-" + start + ":" + count);
            }
        });
        List<Event> events = Arrays.asList(event(4), event(3), event(2));
        adapter.updateItems(events);

        assertEquals(events, adapter.getData());
        assertEquals(Arrays.asList("-1:1", "+0:2"), changes);
    }

    private static Event event(long id) {
        Event event = new Event();
        event.setId(id);
        return event;
    }

    @Test public void bindsPushedCommits() {
        FeedsViewHolder holder = bind("{\"type\":\"PushEvent\",\"actor\":{\"login\":\"octocat\"},\"repo\":{\"name\":\"a/b\"},"
                + "\"created_at\":\"2026-12-29T08:00:00Z\",\"payload\":{\"ref\":\"refs/heads/main\",\"size\":2,\"commits\":["
                + "{\"sha\":\"0123456789\",\"message\":\"Subject\\n\\nBody\"},{\"sha\":\"abcdef0123\",\"message\":\"Second\"}]}}");

        assertDescription("2 new commits\n0123456 Subject\nabcdef0 Second", holder);
    }

    @Test public void bindsPullRequestTitleForEveryAction() {
        FeedsViewHolder holder = bind("{\"type\":\"PullRequestEvent\",\"actor\":{\"login\":\"octocat\"},\"repo\":{\"name\":\"a/b\"},"
                + "\"created_at\":\"2026-12-29T08:00:00Z\","
                + "\"payload\":{\"action\":\"assigned\",\"pull_request\":{\"number\":7,\"title\":\"Title\"}}}");

        assertDescription("Title", holder);
    }

    private static void assertDescription(String expected, FeedsViewHolder holder) {
        TextView description = holder.itemView.findViewById(R.id.description);
        assertEquals(expected, description.getText().toString());
        assertEquals(View.VISIBLE, description.getVisibility());
    }

    private FeedsViewHolder bind(String json) {
        FragmentActivity activity = Robolectric.buildActivity(FragmentActivity.class).get();
        activity.setTheme(R.style.ThemeLight);
        Event event = RestProvider.gson.fromJson(json, Event.class);
        FeedsAdapter adapter = new FeedsAdapter(new ArrayList<>(Collections.singletonList(event)));
        FeedsViewHolder holder = adapter.onCreateViewHolder(new FrameLayout(activity), 0);
        adapter.onBindViewHolder(holder, 0);
        return holder;
    }
}

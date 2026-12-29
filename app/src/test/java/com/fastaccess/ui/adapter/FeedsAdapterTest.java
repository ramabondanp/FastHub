package com.fastaccess.ui.adapter;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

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
import java.util.Collections;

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

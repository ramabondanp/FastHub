package com.fastaccess.data.dao;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The answer of GitHub to {@link com.fastaccess.provider.rest.DiscussionUrlLoader#QUERY}. Parts GitHub can not answer are missing.
 */
public class DiscussionsResponseModel {
    @Nullable private Data data;

    /**
     * The latest discussions of the repository, followed by those the search found.
     */
    @NonNull public List<DiscussionModel> getDiscussions() {
        List<DiscussionModel> discussions = new ArrayList<>();
        if (data == null) return discussions;
        if (data.repository != null) add(discussions, data.repository.discussions);
        add(discussions, data.search);
        return discussions;
    }

    private static void add(@NonNull List<DiscussionModel> discussions, @Nullable Nodes nodes) {
        if (nodes == null || nodes.nodes == null) return;
        for (DiscussionModel discussion : nodes.nodes) {
            if (discussion != null) discussions.add(discussion);
        }
    }

    private static class Data {
        @Nullable private Repository repository;
        @Nullable private Nodes search;
    }

    private static class Repository {
        @Nullable private Nodes discussions;
    }

    private static class Nodes {
        @Nullable private List<DiscussionModel> nodes;
    }
}

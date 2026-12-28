package com.fastaccess.ui.widgets.contributions;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Copyright 2016 Javier González
 * All right reserved.
 */
public class ContributionsProvider {

    /**
     * Parses github.com/users/{login}/contributions, a table with one row per weekday.
     *
     * @return the days in chronological order, which is what {@link GitHubContributionsView} draws.
     */
    @NonNull public List<ContributionsDay> getContributions(@Nullable String html) {
        Map<String, ContributionsDay> days = new TreeMap<>(); // ISO dates sort chronologically
        if (html == null) return new ArrayList<>();
        for (Element day : Jsoup.parse(html).select("[data-date][data-level]")) {
            String date = day.attr("data-date");
            String level = day.attr("data-level");
            if (!date.matches("\\d{4}-\\d{2}-\\d{2}") || !level.matches("[0-4]")) continue;
            days.put(date, new ContributionsDay(
                    Integer.parseInt(date.substring(0, 4)),
                    Integer.parseInt(date.substring(5, 7)),
                    Integer.parseInt(date.substring(8, 10)),
                    Integer.parseInt(level)));
        }
        return new ArrayList<>(days.values());
    }
}

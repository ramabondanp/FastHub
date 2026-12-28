package com.fastaccess.ui.widgets.contributions;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ContributionsProviderTest {

    private static String day(String date, String level) {
        return "<td data-ix=\"0\" data-date=\"" + date + "\" data-level=\"" + level + "\" class=\"ContributionCalendar-day\"></td>";
    }

    @Test public void sortsWeekdayRowsChronologically() {
        String html = "<table><tr>" + day("2025-12-28", "1") + day("2026-01-04", "0") + "</tr>"
                + "<tr>" + day("2025-12-29", "4") + day("2026-01-05", "2") + "</tr></table>";
        List<ContributionsDay> days = new ContributionsProvider().getContributions(html);
        assertEquals(4, days.size());
        assertEquals(28, days.get(0).day);
        assertEquals(1, days.get(0).level);
        assertEquals(29, days.get(1).day);
        assertEquals(4, days.get(1).level);
        assertEquals(2026, days.get(2).year);
        assertEquals(1, days.get(2).month);
        assertEquals(5, days.get(3).day);
    }

    @Test public void ignoresUnknownMarkup() {
        ContributionsProvider provider = new ContributionsProvider();
        assertTrue(provider.getContributions(null).isEmpty());
        assertTrue(provider.getContributions("<rect fill=\"#ebedf0\"/>").isEmpty());
        assertTrue(provider.getContributions("<table><tr>" + day("soon", "x") + "</tr></table>").isEmpty());
    }
}

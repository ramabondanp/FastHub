package com.fastaccess.ui.modules.feeds;

import com.fastaccess.data.dao.model.Event;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class FeedsPresenterTest {

    private static Event event(Date date) {
        Event event = new Event();
        event.setCreatedAt(date);
        return event;
    }

    @Test public void sortsNewestFirstAndUndatedLast() {
        Event old = event(new Date(1000)), undated = event(null), recent = event(new Date(3000)), middle = event(new Date(2000));
        List<Event> events = new ArrayList<>(Arrays.asList(old, undated, recent, middle));
        FeedsPresenter.sortByDate(events);
        assertEquals(new Date(3000), events.get(0).getCreatedAt());
        assertEquals(new Date(2000), events.get(1).getCreatedAt());
        assertEquals(new Date(1000), events.get(2).getCreatedAt());
        assertEquals(null, events.get(3).getCreatedAt());
    }
}

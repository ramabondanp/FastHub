package com.fastaccess.helper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NotificationDurationTest {

    @Test public void readsMinutes() {
        assertEquals(60 * 60, PrefGetter.notificationDurationMillis("60"));
        assertEquals(30 * 60, PrefGetter.notificationDurationMillis("30"));
    }

    @Test public void readsTheOldDefault() {
        assertEquals(30 * 60, PrefGetter.notificationDurationMillis("30 minutes"));
        assertEquals(30 * 60, PrefGetter.notificationDurationMillis("30 menit"));
    }
}

package com.fastaccess.data.dao;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;

public class FilterOptionsModelTest {

    @Test public void sortsByLastPushFirst() {
        Map<String, String> query = new FilterOptionsModel().getQueryMap();
        assertEquals("pushed", query.get("sort"));
        assertEquals("desc", query.get("direction"));
    }

    @Test public void sortsOrganizationsToo() {
        FilterOptionsModel model = new FilterOptionsModel();
        model.setOrg(true);
        model.setSort("Full Name");
        model.setSortDirection("Ascending");
        assertEquals("full_name", model.getQueryMap().get("sort"));
        assertEquals("asc", model.getQueryMap().get("direction"));
    }
}

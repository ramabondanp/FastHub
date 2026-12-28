package com.fastaccess.data.dao;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EditRepoFileModelTest {

    private static String commitPath(String path, boolean isEdit) {
        return new EditRepoFileModel("login", "repo", path, "main", null, null, null, isEdit).getCommitPath("new.txt");
    }

    @Test public void createsFilesInsideTheOpenFolder() {
        assertEquals("new.txt", commitPath("", false));
        assertEquals("new.txt", commitPath(null, false));
        assertEquals("docs/api/new.txt", commitPath("docs/api", false));
        assertEquals("docs/new.txt", commitPath("docs/", false));
    }

    @Test public void editsTheFileItself() {
        assertEquals("docs/old.txt", commitPath("docs/old.txt", true));
    }
}

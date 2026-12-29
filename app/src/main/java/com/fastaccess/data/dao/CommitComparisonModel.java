package com.fastaccess.data.dao;

import com.fastaccess.data.dao.model.Commit;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
public class CommitComparisonModel {
    private int totalCommits;
    private Commit mergeBaseCommit;
}

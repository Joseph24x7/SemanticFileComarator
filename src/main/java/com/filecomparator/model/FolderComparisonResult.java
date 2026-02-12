package com.filecomparator.model;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class FolderComparisonResult {
    private String folder1Path;
    private String folder2Path;
    private List<FileComparisonResult> results;
    private int totalFiles;
    private int identicalFiles;
    private int differentFiles;
    private int missingFiles;
    private int errorFiles;

    public FolderComparisonResult() {
        this.results = new ArrayList<>();
    }

    public void addResult(FileComparisonResult result) {
        this.results.add(result);
    }

}

package com.filecomparator.model;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Setter
@Getter
public class FileComparisonResult {
    private String fileName;
    private ComparisonStatus status;
    private List<String> differences;
    private String errorMessage;

    public FileComparisonResult() {
        this.differences = new ArrayList<>();
    }

    public FileComparisonResult(String fileName, ComparisonStatus status) {
        this.fileName = fileName;
        this.status = status;
        this.differences = new ArrayList<>();
    }

    public void addDifference(String difference) {
        this.differences.add(difference);
    }

    public enum ComparisonStatus {
        IDENTICAL,
        DIFFERENT,
        MISSING_IN_FOLDER1,
        MISSING_IN_FOLDER2,
        ERROR
    }
}

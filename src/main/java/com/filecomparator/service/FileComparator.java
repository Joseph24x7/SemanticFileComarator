package com.filecomparator.service;

import java.nio.file.Path;
import java.util.List;

/**
 * Interface for comparing files of different formats.
 */
public interface FileComparator {

    /**
     * Checks if two files are equal.
     *
     * @param file1 the first file path
     * @param file2 the second file path
     * @return true if the files are equal, false otherwise
     * @throws Exception if an error occurs during comparison
     */
    boolean areEqual(Path file1, Path file2) throws Exception;

    /**
     * Finds differences between two files.
     *
     * @param file1 the first file path
     * @param file2 the second file path
     * @return a list of differences found between the files
     * @throws Exception if an error occurs during comparison
     */
    List<String> findDifferences(Path file1, Path file2) throws Exception;
}


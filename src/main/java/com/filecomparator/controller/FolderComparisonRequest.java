package com.filecomparator.controller;

/**
 * Record for folder comparison request using Java 25 sealed records.
 * This uses the modern Java record syntax instead of traditional POJO.
 */
public record FolderComparisonRequest(String folder1Path, String folder2Path) {
}


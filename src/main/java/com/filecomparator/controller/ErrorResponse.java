package com.filecomparator.controller;

/**
 * Record for error response using Java 25 record syntax.
 */
public record ErrorResponse(String error, String message) {
    public ErrorResponse(String message) {
        this("COMPARISON_FAILED", message);
    }
}


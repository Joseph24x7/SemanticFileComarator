package com.filecomparator.exception;

/**
 * Sealed exception hierarchy using Java 17+ sealed classes.
 * This demonstrates modern Java exception design.
 */
public sealed class ComparisonException extends RuntimeException permits
    FileNotFoundException,
    ComparisonFailedException,
    ValidationException {

    public ComparisonException(String message) {
        super(message);
    }

    public ComparisonException(String message, Throwable cause) {
        super(message, cause);
    }
}

/**
 * Exception thrown when a file is not found during comparison.
 */
final class FileNotFoundException extends ComparisonException {
    public FileNotFoundException(String filePath) {
        super("File not found: " + filePath);
    }
}

/**
 * Exception thrown when comparison operation fails.
 */
final class ComparisonFailedException extends ComparisonException {
    public ComparisonFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}

/**
 * Exception thrown when validation fails.
 */
final class ValidationException extends ComparisonException {
    public ValidationException(String message) {
        super(message);
    }
}


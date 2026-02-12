package com.filecomparator.service;

import com.filecomparator.model.FileComparisonResult;
import com.filecomparator.model.FolderComparisonResult;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.VirtualThreadTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class FolderComparisonService {

    private final JsonComparatorService jsonComparator;
    private final XmlComparatorService xmlComparator;
    private final VirtualThreadTaskExecutor virtualThreadTaskExecutor;

    public FolderComparisonResult compareFolders(String folder1Path, String folder2Path) throws IOException {
        Path path1 = Paths.get(folder1Path);
        Path path2 = Paths.get(folder2Path);

        if (!Files.exists(path1) || !Files.isDirectory(path1)) {
            throw new IllegalArgumentException("Folder 1 does not exist or is not a directory: " + folder1Path);
        }

        if (!Files.exists(path2) || !Files.isDirectory(path2)) {
            throw new IllegalArgumentException("Folder 2 does not exist or is not a directory: " + folder2Path);
        }

        FolderComparisonResult result = new FolderComparisonResult();
        result.setFolder1Path(folder1Path);
        result.setFolder2Path(folder2Path);

        // Get all files from both folders
        Map<String, Path> filesInFolder1 = getAllFiles(path1);
        Map<String, Path> filesInFolder2 = getAllFiles(path2);

        Set<String> allRelativePaths = new HashSet<>();
        allRelativePaths.addAll(filesInFolder1.keySet());
        allRelativePaths.addAll(filesInFolder2.keySet());

        AtomicInteger identical = new AtomicInteger();
        AtomicInteger different = new AtomicInteger();
        AtomicInteger missing = new AtomicInteger();
        AtomicInteger error = new AtomicInteger();

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (String relativePath : allRelativePaths) {

            CompletableFuture<Void> future =
                    CompletableFuture.runAsync(() -> processFile(relativePath, filesInFolder1, filesInFolder2, identical, missing, different, error, result),
                            virtualThreadTaskExecutor);

            futures.add(future);

        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        result.setTotalFiles(allRelativePaths.size());
        result.setIdenticalFiles(identical.get());
        result.setDifferentFiles(different.get());
        result.setMissingFiles(missing.get());
        result.setErrorFiles(error.get());

        return result;
    }

    private void processFile(String relativePath, Map<String, Path> filesInFolder1, Map<String, Path> filesInFolder2, AtomicInteger identical,
                             AtomicInteger missing, AtomicInteger different, AtomicInteger error, FolderComparisonResult result) {

        log.info("Thread: {}", Thread.currentThread());

        Path file1 = filesInFolder1.get(relativePath);
        Path file2 = filesInFolder2.get(relativePath);

        FileComparisonResult fileResult = new FileComparisonResult();
        fileResult.setFileName(relativePath);

        if (file1 == null) {
            fileResult.setStatus(FileComparisonResult.ComparisonStatus.MISSING_IN_FOLDER1);
            missing.getAndIncrement();
        } else if (file2 == null) {
            fileResult.setStatus(FileComparisonResult.ComparisonStatus.MISSING_IN_FOLDER2);
            missing.getAndIncrement();
        } else {
            try {
                compareFiles(file1, file2, fileResult);
                switch (fileResult.getStatus()) {
                    case IDENTICAL -> identical.getAndIncrement();
                    case DIFFERENT -> different.getAndIncrement();
                    case ERROR -> error.getAndIncrement();
                    default -> {
                    }
                }
            } catch (Exception e) {
                fileResult.setStatus(FileComparisonResult.ComparisonStatus.ERROR);
                fileResult.setErrorMessage(e.getMessage());
                error.getAndIncrement();
            }
        }

        result.addResult(fileResult);

    }

    private Map<String, Path> getAllFiles(Path folder) throws IOException {
        Map<String, Path> files = new HashMap<>();

        Files.walkFileTree(folder, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(@NonNull Path file, @NonNull BasicFileAttributes attrs) {
                if (attrs.isRegularFile()) {
                    String relativePath = folder.relativize(file).toString();
                    files.put(relativePath, file);
                }
                return FileVisitResult.CONTINUE;
            }
        });

        return files;
    }

    private void compareFiles(Path file1, Path file2, FileComparisonResult result) throws Exception {
        String fileName = file1.getFileName().toString().toLowerCase();

        switch (fileName) {
            case String s when s.endsWith(".json") -> compareJsonFiles(file1, file2, result);
            case String s when s.endsWith(".xml") -> compareXmlFiles(file1, file2, result);
            default -> compareBinaryFiles(file1, file2, result);
        }
    }

    private void compareJsonFiles(Path file1, Path file2, FileComparisonResult result) {
        compareWithComparator(file1, file2, result, jsonComparator, "JSON");
    }

    private void compareXmlFiles(Path file1, Path file2, FileComparisonResult result) {
        compareWithComparator(file1, file2, result, xmlComparator, "XML");
    }

    private void compareWithComparator(Path file1, Path file2, FileComparisonResult result,
                                       FileComparator comparator, String fileType) {
        try {
            boolean areEqual = comparator.areEqual(file1, file2);

            if (areEqual) {
                result.setStatus(FileComparisonResult.ComparisonStatus.IDENTICAL);
            } else {
                result.setStatus(FileComparisonResult.ComparisonStatus.DIFFERENT);
                List<String> differences = comparator.findDifferences(file1, file2);
                result.setDifferences(differences);
            }
        } catch (Exception e) {
            result.setStatus(FileComparisonResult.ComparisonStatus.ERROR);
            result.setErrorMessage("Error comparing " + fileType + " files: " + e.getMessage());
        }
    }

    private void compareBinaryFiles(Path file1, Path file2, FileComparisonResult result) throws IOException {
        byte[] content1 = Files.readAllBytes(file1);
        byte[] content2 = Files.readAllBytes(file2);

        if (Arrays.equals(content1, content2)) {
            result.setStatus(FileComparisonResult.ComparisonStatus.IDENTICAL);
        } else {
            result.setStatus(FileComparisonResult.ComparisonStatus.DIFFERENT);
            result.addDifference("Binary files are different (byte-by-byte comparison)");
        }
    }
}

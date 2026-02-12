package com.filecomparator.controller;

import com.filecomparator.model.FolderComparisonResult;
import com.filecomparator.service.FolderComparisonService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/compare")
@CrossOrigin(origins = "*", allowedHeaders = "*")
public class FileComparisonController {

    private final FolderComparisonService folderComparisonService;

    @PostMapping("/folders")
    public ResponseEntity<?> compareFolders(@RequestBody FolderComparisonRequest request) {
        try {
            log.info("Received request to compare folders:");
            log.info("Folder 1: {}", request.getFolder1Path());
            log.info("Folder 2: {}", request.getFolder2Path());

            FolderComparisonResult result = folderComparisonService.compareFolders(
                    request.getFolder1Path(),
                    request.getFolder2Path()
            );
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("Validation error: {}", e.getMessage());
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("Error comparing folders: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(new ErrorResponse(e.getMessage()));
        }
    }

    @Getter
    @Setter
    public static class ErrorResponse {
        private String error;
        private String message;

        public ErrorResponse(String message) {
            this.error = "COMPARISON_FAILED";
            this.message = message;
        }

    }

    @Getter
    @Setter
    public static class FolderComparisonRequest {
        private String folder1Path;
        private String folder2Path;
    }
}

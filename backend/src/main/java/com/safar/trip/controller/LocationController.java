package com.safar.trip.controller;

import com.safar.trip.dto.LocationBatchRequest;
import com.safar.trip.service.LocationService;
import com.safar.trip.service.TrackingConsentDeniedException;
import jakarta.validation.Valid;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/tourist/locations")
public class LocationController {
    private final LocationService service;

    public LocationController(LocationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> upload(@Valid @RequestBody LocationBatchRequest request) {
        LocationService.IngestResult result = service.ingest(request);
        return ResponseEntity.accepted().body(Map.of(
            "received", result.received(),
            "saved", result.saved(),
            "duplicates", result.duplicates()
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .orElse("Invalid location payload");
        return ResponseEntity.badRequest().body(Map.of("error", "VALIDATION_ERROR", "message", message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(Map.of(
            "error", "MALFORMED_REQUEST",
            "message", "Malformed JSON, UUID, or timestamp format"
        ));
    }

    @ExceptionHandler(TrackingConsentDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleConsentDenied(TrackingConsentDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
            "error", "TRACKING_CONSENT_DENIED",
            "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDataError(DataAccessException ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
            "error", "STORAGE_ERROR",
            "message", "Unable to store location pings"
        ));
    }
}

package com.safar.touristid;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/safety/booth/tourists")
public class BoothController {

    private final BoothTouristService boothTouristService;
    private final ChainOutboxWorker chainOutboxWorker;

    public BoothController(BoothTouristService boothTouristService,
                           ChainOutboxWorker chainOutboxWorker) {
        this.boothTouristService = boothTouristService;
        this.chainOutboxWorker = chainOutboxWorker;
    }

    @PostMapping("/outbox-sync")
    public java.util.Map<String, Object> triggerOutboxSync() {
        chainOutboxWorker.processPendingOutbox();
        return java.util.Map.of("status", "SYNC_TRIGGERED");
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public IssueTouristResponse issueJson(@Valid @RequestBody IssueTouristRequest request) {
        return boothTouristService.issueTourist(request, null);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public IssueTouristResponse issueMultipart(
            @Valid @RequestPart("data") IssueTouristRequest request,
            @RequestPart(value = "photo", required = false) MultipartFile photo
    ) {
        return boothTouristService.issueTourist(request, photo);
    }

    @PostMapping(path = "/{touristCode}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BoothTouristSummaryResponse uploadPhoto(
            @PathVariable("touristCode") String touristCode,
            @RequestPart("photo") MultipartFile photo
    ) {
        return boothTouristService.attachPhoto(touristCode, photo);
    }

    @GetMapping
    public List<BoothTouristSummaryResponse> listTourists(
            @RequestParam(value = "q", required = false) String query
    ) {
        return boothTouristService.listOrSearch(query);
    }

    @GetMapping("/{touristCode}")
    public BoothTouristSummaryResponse getTourist(@PathVariable("touristCode") String touristCode) {
        return boothTouristService.getSummary(touristCode);
    }

    @PatchMapping("/{touristCode}/status")
    public BoothTouristSummaryResponse updateStatus(
            @PathVariable("touristCode") String touristCode,
            @Valid @RequestBody UpdateTouristStatusRequest request
    ) {
        return boothTouristService.updateStatus(touristCode, request);
    }
}

package com.bluemoon.backend.controller;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.dto.CreateVoluntaryContributionRequest;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.service.VoluntaryContributionQueries;
import com.bluemoon.backend.service.VoluntaryContributionService;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;

@RestController
@RequestMapping("/api/voluntary-contributions")
public class VoluntaryContributionController {
    private final VoluntaryContributionService service;
    private final VoluntaryContributionQueries queries;
    private final ObjectReader reader;

    public VoluntaryContributionController(VoluntaryContributionService service,
            VoluntaryContributionQueries queries, ObjectMapper mapper) {
        this.service = service;
        this.queries = queries;
        // Dùng BigDecimal ngay từ JSON, không đi qua double; không thay đổi cấu hình API cũ.
        reader = mapper.readerFor(JsonNode.class)
            .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    @PostMapping(consumes = "application/json")
    @PreAuthorize("hasAuthority('PAYMENT_RECORD')")
    public ResponseEntity<Map<String,Object>> record(
            @RequestHeader(value = "Idempotency-Key", required = false) String key,
            @RequestBody String body, @AuthenticationPrincipal BlueMoonUserPrincipal principal) {
        String normalizedKey = VoluntaryContributionService.normalizeKey(key);
        JsonNode json;
        try {
            json = reader.readValue(body);
        } catch (JacksonException ex) {
            throw ApiException.validation("Dữ liệu yêu cầu không đúng định dạng JSON.", Map.of());
        }
        var request = CreateVoluntaryContributionRequest.from(json);
        var result = service.record(request, principal.getUserId(), normalizedKey);
        return ResponseEntity.status(result.created() ? 201 : 200)
            .cacheControl(CacheControl.noStore()).body(result.response());
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PAYMENT_RECORD','REPORT_VIEW')")
    public ResponseEntity<VoluntaryContributionQueries.Page> list(@RequestParam Map<String,String> filters) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(queries.list(filters));
    }

    @GetMapping("/{contributionId}")
    @PreAuthorize("hasAnyAuthority('PAYMENT_RECORD','REPORT_VIEW')")
    public ResponseEntity<Map<String,Object>> detail(@PathVariable String contributionId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(queries.detail(contributionId));
    }
}

package com.bluemoon.backend.controller;

import com.bluemoon.backend.service.FinancialQueries;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class FinancialDocumentController {
    private final FinancialQueries queries;

    public FinancialDocumentController(FinancialQueries queries) {
        this.queries = queries;
    }

    @GetMapping("/receivables/{receivableId}/notice")
    @PreAuthorize("hasAnyAuthority('FEE_CONFIG','PAYMENT_RECORD','REPORT_VIEW')")
    public ResponseEntity<Map<String,Object>> notice(@PathVariable String receivableId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(queries.notice(receivableId));
    }

    @GetMapping("/transactions/{transactionId}/receipt")
    @PreAuthorize("hasAnyAuthority('PAYMENT_RECORD','REPORT_VIEW')")
    public ResponseEntity<Map<String,Object>> receipt(@PathVariable String transactionId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(queries.receipt(transactionId));
    }
}

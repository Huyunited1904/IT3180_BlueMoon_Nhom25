package com.bluemoon.backend.controller;

import com.bluemoon.backend.dto.FeePage;
import com.bluemoon.backend.service.FinancialQueries;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class FinancialQueryController {
    private final FinancialQueries queries;

    public FinancialQueryController(FinancialQueries queries) {
        this.queries = queries;
    }

    @GetMapping("/receivables")
    @PreAuthorize("hasAnyAuthority('FEE_CONFIG','PAYMENT_RECORD','REPORT_VIEW')")
    public FeePage<Map<String,Object>> receivables(@RequestParam Map<String,String> filters) {
        return queries.receivables(filters);
    }

    @GetMapping("/transactions")
    @PreAuthorize("hasAnyAuthority('PAYMENT_RECORD','PAYMENT_CANCEL','REPORT_VIEW')")
    public FeePage<Map<String,Object>> transactions(@RequestParam Map<String,String> filters) {
        return queries.transactions(filters);
    }
}

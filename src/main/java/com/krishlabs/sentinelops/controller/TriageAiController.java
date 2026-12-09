package com.krishlabs.sentinelops.controller;

import com.krishlabs.sentinelops.dto.ai.TriageRequest;
import com.krishlabs.sentinelops.dto.ai.TriageResponse;
import com.krishlabs.sentinelops.service.TriageAiService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/{version}/ai/triage", version = "1.0")
public class TriageAiController {

   private final TriageAiService triageAiService;

    public TriageAiController(TriageAiService triageAiService) {
        this.triageAiService = triageAiService;
    }

    @PostMapping
    public TriageResponse triage(@Valid @RequestBody TriageRequest request) {
        return triageAiService.triage(request.message());
    }
}

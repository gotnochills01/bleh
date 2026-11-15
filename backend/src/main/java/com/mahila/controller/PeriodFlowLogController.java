package com.mahila.controller;

import com.mahila.dto.PeriodFlowLogDTO;
import com.mahila.service.PeriodFlowLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/period-flow-logs")
public class PeriodFlowLogController {
    private final PeriodFlowLogService flowService;
    public PeriodFlowLogController(PeriodFlowLogService flowService) { this.flowService = flowService; }

    @GetMapping
    public ResponseEntity<List<PeriodFlowLogDTO>> getFlowLogs(Authentication authentication) {
        return ResponseEntity.ok(flowService.getFlowLogs(authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<PeriodFlowLogDTO> saveFlowLog(Authentication authentication,
                                                        @RequestBody PeriodFlowLogDTO dto) {
        return ResponseEntity.ok(flowService.saveFlowLog(authentication.getName(), dto));
    }
}

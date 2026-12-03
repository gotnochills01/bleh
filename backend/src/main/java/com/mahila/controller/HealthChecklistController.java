package com.mahila.controller;
import com.mahila.dto.HealthChecklistDTO;
import com.mahila.service.HealthChecklistService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
@RestController @RequestMapping("/api/v1/checklist")
public class HealthChecklistController {
    private final HealthChecklistService service;
    public HealthChecklistController(HealthChecklistService service){this.service=service;}
    @GetMapping public List<HealthChecklistDTO> get(Authentication a,@RequestParam(required=false) LocalDate date){return service.get(a.getName(),date);}
    @PutMapping("/{itemKey}") public HealthChecklistDTO set(Authentication a,@PathVariable String itemKey,@RequestParam(required=false) LocalDate date,@RequestParam Boolean completed){return service.set(a.getName(),date,itemKey,completed);}
    @PutMapping("/reset") public void reset(Authentication a,@RequestParam(required=false) LocalDate date){service.reset(a.getName(),date);}
}

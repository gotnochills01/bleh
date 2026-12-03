package com.mahila.controller;
import com.mahila.dto.MedicationDTO;
import com.mahila.service.MedicationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/v1/medications")
public class MedicationController {
    private final MedicationService service;
    public MedicationController(MedicationService service){this.service=service;}
    @GetMapping public List<MedicationDTO> list(Authentication auth){return service.list(auth.getName());}
    @PostMapping public MedicationDTO create(Authentication auth,@RequestBody MedicationDTO dto){return service.create(auth.getName(),dto);}
    @PutMapping("/{id}") public MedicationDTO update(Authentication auth,@PathVariable Long id,@RequestBody MedicationDTO dto){return service.update(auth.getName(),id,dto);}
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(Authentication auth,@PathVariable Long id){service.delete(auth.getName(),id);return ResponseEntity.noContent().build();}
}

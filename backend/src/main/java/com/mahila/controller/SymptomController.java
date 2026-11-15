package com.mahila.controller;

import com.mahila.dto.SymptomDTO;
import com.mahila.service.SymptomService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/symptoms")
public class SymptomController {

    @Autowired
    private SymptomService symptomService;

    @GetMapping
    public ResponseEntity<List<SymptomDTO>> getSymptoms(Authentication authentication) {
        return ResponseEntity.ok(symptomService.getSymptoms(authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<SymptomDTO> saveSymptom(Authentication authentication, @RequestBody SymptomDTO dto) {
        return ResponseEntity.ok(symptomService.saveSymptom(authentication.getName(), dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SymptomDTO> updateSymptom(Authentication authentication, @PathVariable Long id, @RequestBody SymptomDTO dto) {
        return ResponseEntity.ok(symptomService.updateSymptom(authentication.getName(), id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSymptom(Authentication authentication, @PathVariable Long id) {
        symptomService.deleteSymptom(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/client/{clientRecordId}")
    public ResponseEntity<Void> deleteByClientKey(Authentication authentication, @PathVariable String clientRecordId) {
        symptomService.deleteSymptomByClientKey(authentication.getName(), clientRecordId);
        return ResponseEntity.noContent().build();
    }
}

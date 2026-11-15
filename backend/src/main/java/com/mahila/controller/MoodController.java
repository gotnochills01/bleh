package com.mahila.controller;

import com.mahila.dto.MoodDTO;
import com.mahila.service.MoodService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/moods")
public class MoodController {

    @Autowired
    private MoodService moodService;

    @GetMapping
    public ResponseEntity<List<MoodDTO>> getMoods(Authentication authentication) {
        return ResponseEntity.ok(moodService.getMoods(authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<MoodDTO> saveMood(Authentication authentication, @RequestBody MoodDTO dto) {
        return ResponseEntity.ok(moodService.saveMood(authentication.getName(), dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MoodDTO> updateMood(Authentication authentication, @PathVariable Long id, @RequestBody MoodDTO dto) {
        return ResponseEntity.ok(moodService.updateMood(authentication.getName(), id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMood(Authentication authentication, @PathVariable Long id) {
        moodService.deleteMood(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/client/{clientRecordId}")
    public ResponseEntity<Void> deleteByClientKey(Authentication authentication, @PathVariable String clientRecordId) {
        moodService.deleteMoodByClientKey(authentication.getName(), clientRecordId);
        return ResponseEntity.noContent().build();
    }
}

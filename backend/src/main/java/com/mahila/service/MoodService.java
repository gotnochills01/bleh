package com.mahila.service;

import com.mahila.dto.MoodDTO;
import com.mahila.model.Mood;
import com.mahila.model.User;
import com.mahila.repository.MoodRepository;
import com.mahila.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MoodService {

    @Autowired
    private MoodRepository moodRepository;

    @Autowired
    private UserRepository userRepository;

    public List<MoodDTO> getMoods(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return moodRepository.findByUserIdOrderByLoggedDateDesc(user.getId())
                .stream()
                .filter(m -> !Boolean.TRUE.equals(m.getIsDeleted()))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public MoodDTO saveMood(String email, MoodDTO dto) {
        if (dto == null || dto.getMoodType() == null || dto.getMoodType().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A mood is required.");
        if (dto.getIntensity() != null && (dto.getIntensity() < 1 || dto.getIntensity() > 5)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mood intensity must be between 1 and 5.");
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Mood mood = dto.getClientRecordId() == null ? null
                : moodRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
        if (mood == null && dto.getId() != null) mood = getOwnedMood(user.getId(), dto.getId());
        if (mood == null) mood = Mood.builder().user(user).clientRecordId(dto.getClientRecordId()).build();
        if (!Boolean.TRUE.equals(mood.getIsDeleted())) apply(mood, dto);

        mood = moodRepository.save(mood);
        return mapToDTO(mood);
    }

    public MoodDTO updateMood(String email, Long id, MoodDTO dto) {
        if (dto == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mood details are required.");
        if (dto.getIntensity() != null && (dto.getIntensity() < 1 || dto.getIntensity() > 5)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mood intensity must be between 1 and 5.");
        User user = userRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Mood mood = getOwnedMood(user.getId(), id);
        apply(mood, dto);
        return mapToDTO(moodRepository.save(mood));
    }

    public void deleteMood(String email, Long id) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Mood mood = getOwnedMood(user.getId(), id); mood.setIsDeleted(true); moodRepository.save(mood);
    }

    public void deleteMoodByClientKey(String email, String key) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        moodRepository.findByUserIdAndClientRecordId(user.getId(), key).ifPresent(m -> { m.setIsDeleted(true); moodRepository.save(m); });
    }

    private Mood getOwnedMood(Long userId, Long id) {
        Mood mood = moodRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mood not found"));
        if (!mood.getUser().getId().equals(userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Mood not found");
        return mood;
    }

    private void apply(Mood mood, MoodDTO dto) {
        if (dto.getMoodType() != null) mood.setMoodType(dto.getMoodType());
        if (dto.getIntensity() != null) mood.setIntensity(dto.getIntensity());
        if (dto.getLoggedDate() != null) mood.setLoggedDate(dto.getLoggedDate());
        if (dto.getNotes() != null) mood.setNotes(dto.getNotes());
        if (dto.getClientRecordId() != null) mood.setClientRecordId(dto.getClientRecordId());
    }

    private MoodDTO mapToDTO(Mood m) {
        return MoodDTO.builder()
                .id(m.getId())
                .moodType(m.getMoodType())
                .intensity(m.getIntensity())
                .loggedDate(m.getLoggedDate())
                .notes(m.getNotes())
                .clientRecordId(m.getClientRecordId())
                .build();
    }
}

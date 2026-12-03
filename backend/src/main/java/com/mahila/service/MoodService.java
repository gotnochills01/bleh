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

@Service
public class MoodService {

    @Autowired
    private MoodRepository moodRepository;

    @Autowired
    private UserRepository userRepository;

    public List<MoodDTO> getMoods(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return moodRepository.findByUserIdAndIsDeletedFalseOrderByLoggedDateDesc(user.getId())
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public MoodDTO saveMood(String email, MoodDTO dto) {
        validate(dto);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (dto.getClientRecordId() != null && !dto.getClientRecordId().isBlank()) {
            Mood existing = moodRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
            if (existing != null) {
                if(Boolean.TRUE.equals(existing.getIsDeleted())) return mapToDTO(existing);
                apply(existing,dto); return mapToDTO(moodRepository.save(existing));
            }
        }

        Mood mood = Mood.builder()
                .user(user)
                .clientRecordId(dto.getClientRecordId())
                .moodType(dto.getMoodType())
                .intensity(dto.getIntensity() != null ? dto.getIntensity() : 3)
                .loggedDate(dto.getLoggedDate() != null ? dto.getLoggedDate() : LocalDate.now())
                .notes(dto.getNotes())
                .build();

        mood = moodRepository.save(mood);
        return mapToDTO(mood);
    }

    public MoodDTO updateMood(String email,Long id,MoodDTO dto) {
        User user=userRepository.findByEmail(email).orElseThrow(()->new RuntimeException("User not found"));
        Mood mood=moodRepository.findByIdAndUserId(id,user.getId()).orElseThrow(()->new RuntimeException("Mood not found"));
        if(Boolean.TRUE.equals(mood.getIsDeleted())) throw new RuntimeException("Mood not found");
        validate(dto);apply(mood,dto);return mapToDTO(moodRepository.save(mood));
    }

    public void deleteMood(String email,Long id) {
        User user=userRepository.findByEmail(email).orElseThrow(()->new RuntimeException("User not found"));
        Mood mood=moodRepository.findByIdAndUserId(id,user.getId()).orElseThrow(()->new RuntimeException("Mood not found"));
        mood.setIsDeleted(true);moodRepository.save(mood);
    }

    private void apply(Mood mood,MoodDTO dto){if(dto.getMoodType()!=null)mood.setMoodType(dto.getMoodType());if(dto.getIntensity()!=null)mood.setIntensity(dto.getIntensity());if(dto.getLoggedDate()!=null)mood.setLoggedDate(dto.getLoggedDate());if(dto.getNotes()!=null)mood.setNotes(dto.getNotes());}
    private void validate(MoodDTO dto){if(dto==null||dto.getMoodType()==null||dto.getMoodType().isBlank())throw new IllegalArgumentException("Mood type is required");if(dto.getIntensity()!=null&&(dto.getIntensity()<1||dto.getIntensity()>5))throw new IllegalArgumentException("Mood intensity must be between 1 and 5");}

    private MoodDTO mapToDTO(Mood m) {
        return MoodDTO.builder()
                .id(m.getId())
                .clientRecordId(m.getClientRecordId())
                .moodType(m.getMoodType())
                .intensity(m.getIntensity())
                .loggedDate(m.getLoggedDate())
                .notes(m.getNotes())
                .build();
    }
}

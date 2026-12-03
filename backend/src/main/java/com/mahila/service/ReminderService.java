package com.mahila.service;

import com.mahila.dto.ReminderDTO;
import com.mahila.model.Reminder;
import com.mahila.model.User;
import com.mahila.repository.ReminderRepository;
import com.mahila.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ReminderService {

    @Autowired
    private ReminderRepository reminderRepository;

    @Autowired
    private UserRepository userRepository;

    public List<ReminderDTO> getReminders(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return reminderRepository.findByUserIdOrderByReminderTimeAsc(user.getId())
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public ReminderDTO saveReminder(String email, ReminderDTO dto) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        validate(dto);
        Reminder reminder = Reminder.builder()
                .user(user)
                .reminderType(dto.getReminderType())
                .title(dto.getTitle())
                .reminderTime(dto.getReminderTime())
                .repeatDays(dto.getRepeatDays() != null ? dto.getRepeatDays() : "DAILY")
                .isEnabled(dto.getIsEnabled() != null ? dto.getIsEnabled() : true)
                .build();

        reminder = reminderRepository.save(reminder);
        return mapToDTO(reminder);
    }

    public ReminderDTO updateReminder(String email, Long id, ReminderDTO dto) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        Reminder reminder = reminderRepository.findByIdAndUserId(id, user.getId()).orElseThrow(() -> new RuntimeException("Reminder not found"));
        if (dto.getTitle() != null) reminder.setTitle(dto.getTitle());
        if (dto.getReminderType() != null) reminder.setReminderType(dto.getReminderType());
        if (dto.getReminderTime() != null) reminder.setReminderTime(dto.getReminderTime());
        if (dto.getRepeatDays() != null) reminder.setRepeatDays(dto.getRepeatDays());
        if (dto.getIsEnabled() != null) reminder.setIsEnabled(dto.getIsEnabled());
        return mapToDTO(reminderRepository.save(reminder));
    }

    public void deleteReminder(String email, Long id) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        Reminder reminder = reminderRepository.findByIdAndUserId(id, user.getId()).orElseThrow(() -> new RuntimeException("Reminder not found"));
        reminderRepository.delete(reminder);
    }

    private void validate(ReminderDTO dto) {
        if (dto.getReminderType() == null || dto.getReminderType().isBlank() || dto.getTitle() == null || dto.getTitle().isBlank() || dto.getReminderTime() == null)
            throw new IllegalArgumentException("Reminder type, title, and time are required");
    }

    private ReminderDTO mapToDTO(Reminder r) {
        return ReminderDTO.builder()
                .id(r.getId())
                .reminderType(r.getReminderType())
                .title(r.getTitle())
                .reminderTime(r.getReminderTime())
                .repeatDays(r.getRepeatDays())
                .isEnabled(r.getIsEnabled())
                .build();
    }
}

package com.mahila.service;

import com.mahila.dto.PeriodDTO;
import com.mahila.model.Period;
import com.mahila.model.User;
import com.mahila.repository.PeriodRepository;
import com.mahila.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;
import java.time.temporal.ChronoUnit;

@Service
public class PeriodService {

    @Autowired
    private PeriodRepository periodRepository;

    @Autowired
    private UserRepository userRepository;

    public List<PeriodDTO> getPeriods(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return periodRepository.findByUserIdAndIsDeletedFalseOrderByStartDateDesc(user.getId())
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public PeriodDTO savePeriod(String email, PeriodDTO dto) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (dto.getClientRecordId() != null && !dto.getClientRecordId().isBlank()) {
            Period existing = periodRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
            if (existing != null) {
                if (Boolean.TRUE.equals(existing.getIsDeleted())) return mapToDTO(existing);
                applyAndValidate(user.getId(), existing, dto);
                return mapToDTO(periodRepository.save(existing));
            }
        }

        Period period = Period.builder()
                .user(user)
                .clientRecordId(dto.getClientRecordId())
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .flowLevel(dto.getFlowLevel() != null ? dto.getFlowLevel() : "MEDIUM")
                .painScale(dto.getPainScale() != null ? dto.getPainScale() : 0)
                .notes(dto.getNotes())
                .build();
        validateDates(period);
        validateNoOverlap(user.getId(), period, null);
        period = periodRepository.save(period);
        return mapToDTO(period);
    }

    public PeriodDTO updatePeriod(String email, Long id, PeriodDTO dto) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        Period existing = periodRepository.findById(id).orElseThrow(() -> new RuntimeException("Period not found"));
        if (!existing.getUser().getId().equals(user.getId())) throw new RuntimeException("Unauthorized update attempt!");
        applyAndValidate(user.getId(), existing, dto);
        return mapToDTO(periodRepository.save(existing));
    }

    public void deletePeriod(String email, Long id) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        Period existing = periodRepository.findById(id).orElseThrow(() -> new RuntimeException("Period not found"));
        if (!existing.getUser().getId().equals(user.getId())) throw new RuntimeException("Unauthorized delete attempt!");
        existing.setIsDeleted(true);
        periodRepository.save(existing);
    }

    public void deletePeriodByClientId(String email, String clientRecordId) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        Period existing = periodRepository.findByUserIdAndClientRecordId(user.getId(), clientRecordId)
                .orElseThrow(() -> new RuntimeException("Period not found"));
        existing.setIsDeleted(true);
        periodRepository.save(existing);
    }

    private void applyAndValidate(Long userId, Period period, PeriodDTO dto) {
        if (dto.getStartDate() != null) period.setStartDate(dto.getStartDate());
        if (dto.getEndDate() != null || dto.getStartDate() != null) period.setEndDate(dto.getEndDate());
        if (dto.getFlowLevel() != null) period.setFlowLevel(dto.getFlowLevel());
        if (dto.getPainScale() != null) period.setPainScale(dto.getPainScale());
        if (dto.getNotes() != null) period.setNotes(dto.getNotes());
        validateDates(period);
        validateNoOverlap(userId, period, period.getId());
    }

    private void validateDates(Period period) {
        if (period.getStartDate() == null) throw new IllegalArgumentException("Period start date is required");
        if (period.getEndDate() != null) {
            long days = ChronoUnit.DAYS.between(period.getStartDate(), period.getEndDate());
            if (days < 0) throw new IllegalArgumentException("Period end date must be on or after the start date");
            if (days > 13) throw new IllegalArgumentException("Period duration cannot exceed 14 days");
        }
        if (period.getPainScale() != null && (period.getPainScale() < 0 || period.getPainScale() > 10))
            throw new IllegalArgumentException("Pain scale must be between 0 and 10");
    }

    private void validateNoOverlap(Long userId, Period candidate, Long excludeId) {
        java.time.LocalDate candidateEnd = candidate.getEndDate() == null ? candidate.getStartDate() : candidate.getEndDate();
        List<Period> records = periodRepository.findByUserIdAndIsDeletedFalseOrderByStartDateDesc(userId);
        for (Period other : records) {
            if (excludeId != null && excludeId.equals(other.getId())) continue;
            if (other.getStartDate() == null) continue;
            java.time.LocalDate otherEnd = other.getEndDate() == null ? other.getStartDate() : other.getEndDate();
            if (!candidate.getStartDate().isAfter(otherEnd) && !candidateEnd.isBefore(other.getStartDate()))
                throw new IllegalArgumentException("Period dates overlap an existing entry");
        }
    }

    private PeriodDTO mapToDTO(Period p) {
        return PeriodDTO.builder()
                .id(p.getId())
                .clientRecordId(p.getClientRecordId())
                .startDate(p.getStartDate())
                .endDate(p.getEndDate())
                .flowLevel(p.getFlowLevel())
                .painScale(p.getPainScale())
                .notes(p.getNotes())
                .build();
    }
}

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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PeriodService {

    @Autowired
    private PeriodRepository periodRepository;

    @Autowired
    private UserRepository userRepository;

    public List<PeriodDTO> getPeriods(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return periodRepository.findByUserIdOrderByStartDateDesc(user.getId())
                .stream()
                .filter(p -> !Boolean.TRUE.equals(p.getIsDeleted()))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public PeriodDTO savePeriod(String email, PeriodDTO dto) {
        if (dto == null || dto.getStartDate() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A period start date is required.");
        validateDates(dto);
        if (dto.getPainScale() != null && (dto.getPainScale() < 0 || dto.getPainScale() > 10)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pain score must be between 0 and 10.");
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Period period = dto.getClientRecordId() == null ? null
                : periodRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
        if (period == null && dto.getId() != null) period = getOwnedPeriod(user.getId(), dto.getId());
        if (period == null) period = Period.builder().user(user).clientRecordId(dto.getClientRecordId()).build();
        if (!Boolean.TRUE.equals(period.getIsDeleted())) apply(period, dto);

        period = periodRepository.save(period);
        return mapToDTO(period);
    }

    public PeriodDTO updatePeriod(String email, Long id, PeriodDTO dto) {
        if (dto == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Period details are required.");
        validateDates(dto);
        if (dto.getPainScale() != null && (dto.getPainScale() < 0 || dto.getPainScale() > 10)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pain score must be between 0 and 10.");
        User user = userRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Period period = getOwnedPeriod(user.getId(), id);
        apply(period, dto);
        return mapToDTO(periodRepository.save(period));
    }

    public void deletePeriod(String email, Long id) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Period period = getOwnedPeriod(user.getId(), id); period.setIsDeleted(true); periodRepository.save(period);
    }

    public void deletePeriodByClientKey(String email, String key) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        periodRepository.findByUserIdAndClientRecordId(user.getId(), key).ifPresent(p -> { p.setIsDeleted(true); periodRepository.save(p); });
    }

    private Period getOwnedPeriod(Long userId, Long id) {
        Period period = periodRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Period not found"));
        if (!period.getUser().getId().equals(userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Period not found");
        return period;
    }

    private void apply(Period period, PeriodDTO dto) {
        if (dto.getStartDate() != null) period.setStartDate(dto.getStartDate());
        if (dto.getEndDate() != null) period.setEndDate(dto.getEndDate());
        if (dto.getFlowLevel() != null) period.setFlowLevel(dto.getFlowLevel());
        if (dto.getPainScale() != null) period.setPainScale(dto.getPainScale());
        if (dto.getNotes() != null) period.setNotes(dto.getNotes());
        if (dto.getClientRecordId() != null) period.setClientRecordId(dto.getClientRecordId());
    }

    private void validateDates(PeriodDTO dto) {
        if (dto.getStartDate() != null && dto.getEndDate() != null && dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Period end date must be on or after the start date.");
        }
        if (dto.getFlowLevel() != null && !java.util.Set.of("LIGHT", "MEDIUM", "HEAVY", "SPOTTING").contains(dto.getFlowLevel().toUpperCase(java.util.Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a supported flow level.");
        }
    }

    private PeriodDTO mapToDTO(Period p) {
        return PeriodDTO.builder()
                .id(p.getId())
                .startDate(p.getStartDate())
                .endDate(p.getEndDate())
                .flowLevel(p.getFlowLevel())
                .painScale(p.getPainScale())
                .notes(p.getNotes())
                .clientRecordId(p.getClientRecordId())
                .build();
    }
}

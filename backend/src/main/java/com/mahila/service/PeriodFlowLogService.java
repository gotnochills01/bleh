package com.mahila.service;

import com.mahila.dto.PeriodFlowLogDTO;
import com.mahila.model.PeriodFlowLog;
import com.mahila.model.User;
import com.mahila.repository.PeriodFlowLogRepository;
import com.mahila.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PeriodFlowLogService {
    private static final Set<String> FLOWS = Set.of("LIGHT", "MEDIUM", "HEAVY");
    private final PeriodFlowLogRepository flowRepository;
    private final UserRepository userRepository;

    public PeriodFlowLogService(PeriodFlowLogRepository flowRepository, UserRepository userRepository) {
        this.flowRepository = flowRepository;
        this.userRepository = userRepository;
    }

    public List<PeriodFlowLogDTO> getFlowLogs(String email) {
        User user = findUser(email);
        return flowRepository.findByUserIdOrderByLogDateDesc(user.getId()).stream()
                .filter(log -> !Boolean.TRUE.equals(log.getIsDeleted()))
                .map(this::toDto).collect(Collectors.toList());
    }

    public PeriodFlowLogDTO saveFlowLog(String email, PeriodFlowLogDTO dto) {
        if (dto == null || dto.getLogDate() == null || dto.getClientRecordId() == null
                || dto.getClientRecordId().isBlank() || !FLOWS.contains(dto.getFlowLevel())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a date and light, medium, or heavy flow.");
        }
        User user = findUser(email);
        PeriodFlowLog log = dto.getClientRecordId() == null ? null
                : flowRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
        if (log == null) log = flowRepository.findFirstByUserIdAndLogDateAndIsDeletedFalse(user.getId(), dto.getLogDate()).orElse(null);
        if (log == null) log = PeriodFlowLog.builder().user(user).clientRecordId(dto.getClientRecordId()).build();
        if (Boolean.TRUE.equals(log.getIsDeleted())) return toDto(log);
        log.setLogDate(dto.getLogDate());
        log.setFlowLevel(dto.getFlowLevel());
        if (dto.getClientRecordId() != null) log.setClientRecordId(dto.getClientRecordId());
        return toDto(flowRepository.save(log));
    }

    public void deleteByClientKey(String email, String key) {
        User user = findUser(email);
        flowRepository.findByUserIdAndClientRecordId(user.getId(), key).ifPresent(log -> {
            log.setIsDeleted(true);
            flowRepository.save(log);
        });
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private PeriodFlowLogDTO toDto(PeriodFlowLog log) {
        return PeriodFlowLogDTO.builder().id(log.getId()).logDate(log.getLogDate())
                .flowLevel(log.getFlowLevel()).clientRecordId(log.getClientRecordId()).build();
    }
}

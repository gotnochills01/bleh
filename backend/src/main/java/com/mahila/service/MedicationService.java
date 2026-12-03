package com.mahila.service;
import com.mahila.dto.MedicationDTO;
import com.mahila.model.Medication;
import com.mahila.model.User;
import com.mahila.repository.MedicationRepository;
import com.mahila.repository.UserRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;
@Service
public class MedicationService {
    private final MedicationRepository medications; private final UserRepository users;
    public MedicationService(MedicationRepository medications, UserRepository users) { this.medications=medications; this.users=users; }
    public List<MedicationDTO> list(String email) { User u=user(email); return medications.findByUserIdOrderByMedicationNameAsc(u.getId()).stream().map(this::dto).collect(Collectors.toList()); }
    public MedicationDTO create(String email, MedicationDTO d) { User u=user(email); validate(d); return dto(medications.save(Medication.builder().user(u).medicationName(d.getMedicationName().trim()).dosage(d.getDosage()).frequency(d.getFrequency()).startDate(d.getStartDate()).endDate(d.getEndDate()).notes(d.getNotes()).build())); }
    public MedicationDTO update(String email, Long id, MedicationDTO d) { User u=user(email); Medication m=medications.findByIdAndUserId(id,u.getId()).orElseThrow(()->new IllegalArgumentException("Medication not found")); if(d.getMedicationName()!=null&&!d.getMedicationName().isBlank())m.setMedicationName(d.getMedicationName().trim()); if(d.getDosage()!=null)m.setDosage(d.getDosage()); if(d.getFrequency()!=null)m.setFrequency(d.getFrequency()); if(d.getStartDate()!=null)m.setStartDate(d.getStartDate()); if(d.getEndDate()!=null)m.setEndDate(d.getEndDate()); if(d.getNotes()!=null)m.setNotes(d.getNotes()); return dto(medications.save(m)); }
    public void delete(String email,Long id){User u=user(email); Medication m=medications.findByIdAndUserId(id,u.getId()).orElseThrow(()->new IllegalArgumentException("Medication not found")); medications.delete(m);}
    private User user(String email){return users.findByEmail(email).orElseThrow(()->new IllegalArgumentException("User not found"));}
    private void validate(MedicationDTO d){if(d.getMedicationName()==null||d.getMedicationName().isBlank())throw new IllegalArgumentException("Medication name is required");if(d.getStartDate()!=null&&d.getEndDate()!=null&&d.getEndDate().isBefore(d.getStartDate()))throw new IllegalArgumentException("End date must be on or after start date");}
    private MedicationDTO dto(Medication m){return MedicationDTO.builder().id(m.getId()).medicationName(m.getMedicationName()).dosage(m.getDosage()).frequency(m.getFrequency()).startDate(m.getStartDate()).endDate(m.getEndDate()).notes(m.getNotes()).build();}
}

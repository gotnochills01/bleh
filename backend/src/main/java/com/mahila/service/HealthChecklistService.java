package com.mahila.service;

import com.mahila.dto.HealthChecklistDTO;
import com.mahila.model.HealthChecklistItem;
import com.mahila.model.User;
import com.mahila.repository.HealthChecklistRepository;
import com.mahila.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class HealthChecklistService {
    private record Template(String key,String title,String subtitle) {}
    private static final List<Template> ITEMS=List.of(
        new Template("water","Drink enough water","Hydrate with 8-10 glasses daily for energy and skin health."),
        new Template("nutrition","Eat healthy and nutritious food","Include iron-rich foods, green leafy vegetables and protein."),
        new Template("hygiene","Maintain personal hygiene","Daily personal care and regular sanitary hygiene."),
        new Template("exercise","Exercise or walk regularly","30 minutes of walking, yoga or stretching."),
        new Template("sleep","Get adequate sleep","Aim for 7-8 hours of restful sleep."),
        new Template("menstrual","Track menstrual health","Log cycle dates, flow and symptoms in the tracker."),
        new Template("checkup","Schedule regular health checkups","Routine exams and tests as advised by a clinician."),
        new Template("medicine","Take prescribed medicines on time","Take medicines only as prescribed by your healthcare provider."));
    private final HealthChecklistRepository records; private final UserRepository users;
    public HealthChecklistService(HealthChecklistRepository records,UserRepository users){this.records=records;this.users=users;}
    @Transactional(readOnly=true) public List<HealthChecklistDTO> get(String email,LocalDate date){User u=user(email);LocalDate day=date==null?LocalDate.now():date;Map<String,Boolean> done=records.findByUserIdAndChecklistDate(u.getId(),day).stream().collect(Collectors.toMap(HealthChecklistItem::getItemKey,HealthChecklistItem::getIsCompleted));return ITEMS.stream().map(t->dto(t,day,done.getOrDefault(t.key(),false))).toList();}
    @Transactional public HealthChecklistDTO set(String email,LocalDate date,String key,Boolean completed){User u=user(email);Template t=template(key);LocalDate day=date==null?LocalDate.now():date;if(completed==null)throw new IllegalArgumentException("Completed state is required");HealthChecklistItem row=records.findByUserIdAndChecklistDateAndItemKey(u.getId(),day,key).orElseGet(()->HealthChecklistItem.builder().user(u).checklistDate(day).itemKey(key).build());row.setIsCompleted(completed);records.save(row);return dto(t,day,completed);}
    @Transactional public void reset(String email,LocalDate date){User u=user(email);LocalDate day=date==null?LocalDate.now():date;for(HealthChecklistItem r:records.findByUserIdAndChecklistDate(u.getId(),day))r.setIsCompleted(false);}
    private User user(String e){return users.findByEmail(e).orElseThrow(()->new IllegalArgumentException("User not found"));}
    private Template template(String key){return ITEMS.stream().filter(t->t.key().equals(key)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown checklist item"));}
    private HealthChecklistDTO dto(Template t,LocalDate d,boolean done){return HealthChecklistDTO.builder().itemKey(t.key()).title(t.title()).subtitle(t.subtitle()).checklistDate(d).completed(done).build();}
}

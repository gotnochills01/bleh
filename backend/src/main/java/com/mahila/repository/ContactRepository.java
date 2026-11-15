package com.mahila.repository;

import com.mahila.model.Contact;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ContactRepository extends JpaRepository<Contact, Long> {
    List<Contact> findByUserIdOrderByIsFavoriteDescContactNameAsc(Long userId);
    java.util.Optional<Contact> findByUserIdAndClientRecordId(Long userId, String clientRecordId);
    java.util.Optional<Contact> findFirstByUserIdAndPhoneNumberOrderByIdAsc(Long userId, String phoneNumber);
}

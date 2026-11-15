package com.mahila.service;

import com.mahila.dto.ContactDTO;
import com.mahila.model.Contact;
import com.mahila.model.User;
import com.mahila.repository.ContactRepository;
import com.mahila.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ContactService {

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private UserRepository userRepository;

    public List<ContactDTO> getContacts(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return contactRepository.findByUserIdOrderByIsFavoriteDescContactNameAsc(user.getId())
                .stream()
                .filter(c -> !Boolean.TRUE.equals(c.getIsDeleted()))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public ContactDTO saveContact(String email, ContactDTO dto) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Contact contact = dto.getClientRecordId() == null ? null : contactRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
        if (contact == null && dto.getClientRecordId() != null && dto.getPhoneNumber() != null) contact = contactRepository.findFirstByUserIdAndPhoneNumberOrderByIdAsc(user.getId(), dto.getPhoneNumber()).orElse(null);
        if (contact == null && dto.getId() != null) contact = getOwned(user.getId(), dto.getId());
        if (contact == null) contact = Contact.builder().user(user).clientRecordId(dto.getClientRecordId()).build();
        if (Boolean.TRUE.equals(contact.getIsDeleted())) return mapToDTO(contact);
        if (dto.getContactName() != null) contact.setContactName(dto.getContactName());
        if (dto.getPhoneNumber() != null) contact.setPhoneNumber(dto.getPhoneNumber());
        if (dto.getClientRecordId() != null) contact.setClientRecordId(dto.getClientRecordId());
        if (dto.getCategory() != null) contact.setCategory(dto.getCategory());
        if (dto.getIsFavorite() != null) contact.setIsFavorite(dto.getIsFavorite());

        contact = contactRepository.save(contact);
        return mapToDTO(contact);
    }

    public void deleteContact(String email, Long contactId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Contact contact = getOwned(user.getId(), contactId); contact.setIsDeleted(true); contactRepository.save(contact);
    }

    public ContactDTO updateContact(String email, Long id, ContactDTO dto) { dto.setId(id); return saveContact(email, dto); }
    public void deleteContactByClientKey(String email, String key) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        contactRepository.findByUserIdAndClientRecordId(user.getId(), key).ifPresent(c -> { c.setIsDeleted(true); contactRepository.save(c); });
    }
    private Contact getOwned(Long userId, Long id) {
        Contact c = contactRepository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Contact not found"));
        if (!c.getUser().getId().equals(userId)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Contact not found");
        return c;
    }

    private ContactDTO mapToDTO(Contact c) {
        return ContactDTO.builder()
                .id(c.getId())
                .contactName(c.getContactName())
                .phoneNumber(c.getPhoneNumber())
                .category(c.getCategory())
                .isFavorite(c.getIsFavorite())
                .clientRecordId(c.getClientRecordId())
                .build();
    }
}

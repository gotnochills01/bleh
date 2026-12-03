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

        return contactRepository.findByUserIdAndIsDeletedFalseOrderByIsFavoriteDescContactNameAsc(user.getId())
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public ContactDTO saveContact(String email, ContactDTO dto) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (dto.getClientRecordId() != null && !dto.getClientRecordId().isBlank()) {
            Contact existing = contactRepository.findByUserIdAndClientRecordId(user.getId(), dto.getClientRecordId()).orElse(null);
            if (existing != null) return mapToDTO(existing);
        }

        Contact contact = Contact.builder()
                .user(user)
                .clientRecordId(dto.getClientRecordId())
                .contactName(dto.getContactName())
                .phoneNumber(dto.getPhoneNumber())
                .category(dto.getCategory() != null ? dto.getCategory() : "OTHER")
                .isFavorite(dto.getIsFavorite() != null ? dto.getIsFavorite() : false)
                .build();

        contact = contactRepository.save(contact);
        return mapToDTO(contact);
    }

    public void deleteContact(String email, Long contactId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Contact contact = contactRepository.findById(contactId)
                .orElseThrow(() -> new RuntimeException("Contact not found"));

        if (!contact.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized delete attempt!");
        }

        contact.setIsDeleted(true);
        contactRepository.save(contact);
    }

    public ContactDTO updateContact(String email, Long contactId, ContactDTO dto) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
        Contact contact = contactRepository.findById(contactId).orElseThrow(() -> new RuntimeException("Contact not found"));
        if (!contact.getUser().getId().equals(user.getId()) || Boolean.TRUE.equals(contact.getIsDeleted()))
            throw new RuntimeException("Contact not found");
        if (dto.getContactName() != null) contact.setContactName(dto.getContactName());
        if (dto.getPhoneNumber() != null) contact.setPhoneNumber(dto.getPhoneNumber());
        if (dto.getCategory() != null) contact.setCategory(dto.getCategory());
        if (dto.getIsFavorite() != null) contact.setIsFavorite(dto.getIsFavorite());
        return mapToDTO(contactRepository.save(contact));
    }

    private ContactDTO mapToDTO(Contact c) {
        return ContactDTO.builder()
                .id(c.getId())
                .clientRecordId(c.getClientRecordId())
                .contactName(c.getContactName())
                .phoneNumber(c.getPhoneNumber())
                .category(c.getCategory())
                .isFavorite(c.getIsFavorite())
                .build();
    }
}

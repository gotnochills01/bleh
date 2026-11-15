package com.mahila.controller;

import com.mahila.dto.ContactDTO;
import com.mahila.service.ContactService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/contacts")
public class ContactController {

    @Autowired
    private ContactService contactService;

    @GetMapping
    public ResponseEntity<List<ContactDTO>> getContacts(Authentication authentication) {
        return ResponseEntity.ok(contactService.getContacts(authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<ContactDTO> saveContact(Authentication authentication, @RequestBody ContactDTO dto) {
        return ResponseEntity.ok(contactService.saveContact(authentication.getName(), dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ContactDTO> updateContact(Authentication authentication, @PathVariable Long id, @RequestBody ContactDTO dto) {
        return ResponseEntity.ok(contactService.updateContact(authentication.getName(), id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteContact(Authentication authentication, @PathVariable Long id) {
        contactService.deleteContact(authentication.getName(), id);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/client/{clientRecordId}")
    public ResponseEntity<Void> deleteByClientKey(Authentication authentication, @PathVariable String clientRecordId) {
        contactService.deleteContactByClientKey(authentication.getName(), clientRecordId);
        return ResponseEntity.noContent().build();
    }
}

package com.inno.controller.impl;

import com.inno.service.UserService;
import com.inno.service.dto.UserDtoRequest;
import com.inno.service.dto.UserDtoResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static org.springframework.http.HttpStatus.CREATED;

@RestController
@RequestMapping("internal/users")
public class InternalUserController {
    private final UserService userService;

    public InternalUserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SERVICE')")
    public ResponseEntity<UserDtoResponse> create(@Valid @RequestBody UserDtoRequest createRequest) {
        UserDtoResponse userDtoResponse = userService.create(createRequest);
        return ResponseEntity.status(CREATED).body(userDtoResponse);
    }

    @DeleteMapping(value = "/{id}")
    @PreAuthorize("hasAuthority('SERVICE')")
    public ResponseEntity<Void> deleteById(@PathVariable UUID id) {
        userService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}

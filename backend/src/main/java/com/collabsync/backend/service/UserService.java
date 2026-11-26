package com.collabsync.backend.service;

import com.collabsync.backend.domain.model.User;
import com.collabsync.backend.dto.UserDtos.UserResponse;
import com.collabsync.backend.dto.UserDtos.UserSummary;
import com.collabsync.backend.exception.NotFoundException;
import com.collabsync.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private static final int SEARCH_LIMIT = 10;

    private final UserRepository userRepository;

    public User getById(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    public UserResponse me(Long id) {
        return UserResponse.from(getById(id));
    }

    /** Typeahead for adding project members. Requires 2+ characters to avoid listing every user. */
    public List<UserSummary> search(String query) {
        if (query == null || query.trim().length() < 2) {
            return List.of();
        }
        return userRepository.search(query.trim(), PageRequest.of(0, SEARCH_LIMIT)).stream()
                .map(UserSummary::from)
                .toList();
    }
}

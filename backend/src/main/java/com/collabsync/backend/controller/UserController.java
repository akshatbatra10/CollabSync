package com.collabsync.backend.controller;

import com.collabsync.backend.dto.UserDtos.UserResponse;
import com.collabsync.backend.dto.UserDtos.UserSummary;
import com.collabsync.backend.security.AuthUser;
import com.collabsync.backend.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthUser me) {
        return userService.me(me.id());
    }

    @GetMapping("/search")
    public List<UserSummary> search(@RequestParam String q) {
        return userService.search(q);
    }
}

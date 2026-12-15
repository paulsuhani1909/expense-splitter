package com.splitter.user;

import com.splitter.common.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserRepository users;

    public UserController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal Long userId) {
        return UserDto.from(load(userId));
    }

    @PatchMapping("/me")
    @Transactional
    public UserDto update(@AuthenticationPrincipal Long userId, @Valid @RequestBody UpdateProfileRequest req) {
        User user = load(userId);
        if (req.name() != null) {
            user.setName(req.name().trim());
        }
        if (req.upiId() != null) {
            user.setUpiId(req.upiId().trim());
        }
        if (req.emailReminders() != null) {
            user.setEmailReminders(req.emailReminders());
        }
        return UserDto.from(user);
    }

    private User load(Long userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
    }
}

package com.sportbooking.auth.controller;

import com.sportbooking.auth.repository.UserRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** For other services only. */
@RestController
public class InternalUserController {

    public record UserInfo(Integer id, String name, String email) {
    }

    private final UserRepository users;

    public InternalUserController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/internal/users")
    public List<UserInfo> byIds(@RequestParam List<Integer> ids) {
        return users.findAllById(ids).stream()
                .map(u -> new UserInfo(u.getId(), u.getName(), u.getEmail()))
                .toList();
    }
}

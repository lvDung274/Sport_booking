package com.sportbooking.auth.dto;

import com.sportbooking.auth.entity.enums.Role;

public record LoginResponse(String message, String token, UserSummary user) {

    public record UserSummary(Integer id, String name, Role role) {
    }
}

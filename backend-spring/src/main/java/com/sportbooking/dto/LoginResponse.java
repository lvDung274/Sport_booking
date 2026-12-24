package com.sportbooking.dto;

import com.sportbooking.entity.enums.Role;

public record LoginResponse(String message, String token, UserSummary user) {

    public record UserSummary(Integer id, String name, Role role) {
    }
}

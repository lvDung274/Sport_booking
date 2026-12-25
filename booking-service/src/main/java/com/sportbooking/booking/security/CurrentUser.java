package com.sportbooking.booking.security;

import org.springframework.security.oauth2.jwt.Jwt;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static Integer id(Jwt jwt) {
        return jwt.<Number>getClaim("id").intValue();
    }
}

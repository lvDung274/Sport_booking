package com.sportbooking.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** There is deliberately no "role" field: clients cannot choose their role. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RegisterRequest(String name, String email, String password, String gender) {
}

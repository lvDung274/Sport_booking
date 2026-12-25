package com.sportbooking.booking.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "auth-service")
public interface AuthClient {

    record UserInfo(Integer id, String name, String email) {
    }

    @GetMapping("/internal/users")
    List<UserInfo> users(@RequestParam("ids") List<Integer> ids);
}

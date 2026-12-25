package com.sportbooking.court.controller;

import com.sportbooking.court.dto.CourtCreatedResponse;
import com.sportbooking.court.dto.CourtForm;
import com.sportbooking.court.dto.CourtResponse;
import com.sportbooking.court.dto.MessageResponse;
import com.sportbooking.court.service.CourtService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/courts")
public class CourtController {

    private final CourtService courtService;

    public CourtController(CourtService courtService) {
        this.courtService = courtService;
    }

    @PostMapping
    public CourtCreatedResponse create(@ModelAttribute CourtForm form,
            @RequestParam(name = "image", required = false) MultipartFile image, @AuthenticationPrincipal Jwt jwt) {
        return new CourtCreatedResponse("Tạo sân thành công", courtService.create(form, image, userId(jwt)));
    }

    @GetMapping
    public List<CourtResponse> findMine(@AuthenticationPrincipal Jwt jwt) {
        return courtService.findByOwner(userId(jwt));
    }

    @GetMapping("/{id}")
    public CourtResponse findById(@PathVariable Integer id) {
        return courtService.findById(id);
    }

    @PutMapping("/{id}")
    public MessageResponse update(@PathVariable Integer id, @ModelAttribute CourtForm form,
            @RequestParam(name = "image", required = false) MultipartFile image, @AuthenticationPrincipal Jwt jwt) {
        courtService.update(id, form, image, userId(jwt));
        return new MessageResponse("Cập nhật thành công");
    }

    @DeleteMapping("/{id}")
    public MessageResponse delete(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        courtService.delete(id, userId(jwt));
        return new MessageResponse("Xóa thành công");
    }

    private static Integer userId(Jwt jwt) {
        return jwt.<Number>getClaim("id").intValue();
    }
}

package com.sportbooking.court.dto;

/** Multipart form fields for creating and updating a court. The image is sent as the "image" part. */
public record CourtForm(String courtName, String description, String courtTypeId, String courtQuantity,
        String province, String district, String ward, String street, String latitude, String longitude) {
}

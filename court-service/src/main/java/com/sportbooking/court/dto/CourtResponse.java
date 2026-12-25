package com.sportbooking.court.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.sportbooking.court.entity.Address;
import com.sportbooking.court.entity.Court;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;

public record CourtResponse(
        Integer courtId,
        Integer ownerId,
        Integer courtTypeId,
        Integer addressId,
        String courtName,
        String description,
        String imageUrl,
        Integer courtQuantity,
        String courtStatus,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSX", timezone = "UTC")
        Instant createdAt,
        String courtTypeName,
        String province,
        String district,
        String ward,
        String street,
        String latitude,
        String longitude) {

    public static CourtResponse from(Court court) {
        Address address = court.getAddress();
        return new CourtResponse(court.getId(), court.getOwnerId(), court.getCourtType().getId(), address.getId(),
                court.getName(), court.getDescription(), court.getImageUrl(), court.getQuantity(), court.getStatus(),
                court.getCreatedAt() == null ? null
                        : court.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant(),
                court.getCourtType().getName(), address.getProvince(), address.getDistrict(), address.getWard(),
                address.getStreet(), plain(address.getLatitude()), plain(address.getLongitude()));
    }

    public CourtResponse withImageUrl(String url) {
        return new CourtResponse(courtId, ownerId, courtTypeId, addressId, courtName, description, url, courtQuantity,
                courtStatus, createdAt, courtTypeName, province, district, ward, street, latitude, longitude);
    }

    // toString() would render zero as "0E-8"
    private static String plain(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}

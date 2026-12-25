package com.sportbooking.booking.repository;

import com.sportbooking.booking.entity.Payment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Integer> {

    Optional<Payment> findByBookingId(Integer bookingId);

    List<Payment> findByBookingIdIn(Collection<Integer> bookingIds);

    Optional<Payment> findByTransactionCode(String transactionCode);
}

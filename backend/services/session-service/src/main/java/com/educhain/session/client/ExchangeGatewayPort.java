package com.educhain.session.client;

import java.util.Optional;

public interface ExchangeGatewayPort {

    Optional<InternalBookingSnapshotDto> getBooking(Long bookingId);
}

package com.educhain.session.client;

import java.util.Optional;

public interface UserGatewayPort {

    Optional<InternalUserSummaryDto> getUserSummary(Long userId);
}

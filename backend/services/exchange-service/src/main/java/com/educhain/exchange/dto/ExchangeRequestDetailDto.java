package com.educhain.exchange.dto;

import java.util.List;

public record ExchangeRequestDetailDto(
        ExchangeRequestDto request,
        List<ExchangeStatusHistoryDto> history,
        List<CounterProposalDto> counterProposals,
        List<SlotProposalDto> slotProposals
) {
}

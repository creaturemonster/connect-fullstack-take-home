package com.challenge.transactions.dto;

import java.util.List;

public record TransactionListResponse(
        List<TransactionEntryDto> transactions,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {}

package com.challenge.transactions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.challenge.transactions.domain.Transaction;
import com.challenge.transactions.domain.TransactionStatus;
import com.challenge.transactions.domain.TransactionType;
import com.challenge.transactions.dto.TransactionListResponse;
import com.challenge.transactions.dto.WebhookEventDto;
import com.challenge.transactions.repository.TransactionRepository;
import com.challenge.transactions.service.TransactionService;

class TransactionServiceTest {

    private TransactionRepository repository;
    private TransactionService service;

    @BeforeEach
    void setUp() {
        repository = mock(TransactionRepository.class);
        service = new TransactionService(repository);
        when(repository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private WebhookEventDto event(String type, String sourceId, String status) {
        return new WebhookEventDto(type, 1001L, sourceId, "ref-" + sourceId, "REF", "desc",
                status, "EUR", new BigDecimal("10.00"), new BigDecimal("10.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, "CARD", "2026-01-01", false, false);
    }

    private Transaction existing(String type) {
        Transaction t = new Transaction();
        t.setId("existing-id");
        t.setTransactionType(TransactionType.valueOf(type));
        t.setSourceId("1");
        t.setSupplierId(1001L);
        t.setStatus(TransactionStatus.COMPLETED);
        return t;
    }

    @Test
    void payoutWebhookWithSameSourceIdAsOrderCreatesSeparateTransaction() {
        Transaction order = existing("ORDER");
        when(repository.findBySourceIdAndTransactionType("1", TransactionType.ORDER)).thenReturn(Optional.of(order));
        when(repository.findBySourceIdAndTransactionType("1", TransactionType.PAYOUT)).thenReturn(Optional.empty());

        Transaction payout = service.upsertFromWebhook(event("PAYOUT", "1", "PAID"));

        assertThat(payout).isNotSameAs(order);
        assertThat(payout.getTransactionType()).isEqualTo(TransactionType.PAYOUT);
        // The original ORDER row must not be mutated / re-typed.
        assertThat(order.getTransactionType()).isEqualTo(TransactionType.ORDER);
        assertThat(order.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
    }

    @Test
    void sameTypeWebhookUpdatesExistingRowInPlace() {
        Transaction order = existing("ORDER");
        when(repository.findBySourceIdAndTransactionType("1", TransactionType.ORDER)).thenReturn(Optional.of(order));

        Transaction result = service.upsertFromWebhook(event("ORDER", "1", "REFUNDED"));

        assertThat(result).isSameAs(order);
        assertThat(result.getId()).isEqualTo("existing-id");
        assertThat(result.getStatus()).isEqualTo(TransactionStatus.REFUNDED);
        verify(repository).save(order);
    }

    @Test
    void pageSizeIsClampedToTen() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        when(repository.findTransactions(eq(1001L), any(), any(), any(), any(), captor.capture()))
                .thenReturn(new PageImpl<>(List.of(), org.springframework.data.domain.PageRequest.of(0, 10), 0));

        TransactionListResponse r = service.listTransactions(1001L, null, null, null, null, 0, 50);

        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(r.size()).isEqualTo(10);
        assertThat(r.page()).isEqualTo(0);
    }

    @Test
    void negativePageAndNonPositiveSizeAreNormalised() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        when(repository.findTransactions(eq(1001L), any(), any(), any(), any(), captor.capture()))
                .thenReturn(new PageImpl<>(List.of(), org.springframework.data.domain.PageRequest.of(0, 10), 0));

        service.listTransactions(1001L, null, null, null, null, -3, 0);

        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
    }
}

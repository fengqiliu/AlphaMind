package com.alphamind.portfolio;

import com.alphamind.time.MarketTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PortfolioCashFlowServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private final PortfolioCashFlowRepository repository = mock(PortfolioCashFlowRepository.class);
    // 上海 12-21 00:30 = UTC 12-20 16:30：今天按上海日历算。
    private final PortfolioCashFlowService service = new PortfolioCashFlowService(repository,
            Clock.fixed(TODAY.atTime(0, 30).atZone(MarketTime.ZONE).toInstant(), MarketTime.ZONE));

    @Test
    void savesTrimmedNoteAndBlankNoteAsNull() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var saved = service.add(TODAY, -30_000, "  取出用于购房 ");
        assertEquals(TODAY, saved.getFlowDate());
        assertEquals(-30_000, saved.getAmount());
        assertEquals("取出用于购房", saved.getNote());
        assertNotNull(saved.getCreatedAt());

        assertNull(service.add(TODAY, 5_000, "   ").getNote());
    }

    @Test
    void rejectsFutureDateZeroAndInvalidAmounts() {
        assertThrows(IllegalArgumentException.class, () -> service.add(TODAY.plusDays(1), 1_000, null));
        assertThrows(IllegalArgumentException.class, () -> service.add(TODAY, 0, null));
        assertThrows(IllegalArgumentException.class, () -> service.add(TODAY, Double.NaN, null));
        assertThrows(IllegalArgumentException.class, () -> service.add(TODAY, 2e12, null));
        verify(repository, never()).save(any());
    }

    @Test
    void deleteReportsMissingRecord() {
        when(repository.existsById(7L)).thenReturn(true);
        assertTrue(service.delete(7));
        verify(repository).deleteById(7L);

        when(repository.existsById(8L)).thenReturn(false);
        assertFalse(service.delete(8));
        verify(repository, never()).deleteById(8L);
    }
}

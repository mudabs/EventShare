package com.eventshare.api.media.processing;

import com.eventshare.api.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** W2: a poll works until the queue is empty, and stops early when the app is closing. */
@ExtendWith(MockitoExtension.class)
class MediaProcessingSchedulerTest {

    @Mock MediaWorkQueue queue;
    @Mock MediaProcessingService processor;

    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private MediaProcessingScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new MediaProcessingScheduler(queue, processor, new AppProperties(
                "http://localhost:3000", null, null, null, null,
                new AppProperties.Processing(true, 600, "00:00:01.000", 3, 300), null));
    }

    @Test
    void onePollEmptiesTheQueue() {
        when(queue.claim(eq(3), any())).thenReturn(List.of(first), List.of(second), List.of());

        scheduler.poll();

        verify(processor).process(first);
        verify(processor).process(second);
        verify(queue, times(3)).claim(eq(3), any());
    }

    @Test
    void closingTheAppFinishesTheCurrentBatchAndClaimsNoMore() {
        when(queue.claim(eq(3), any())).thenReturn(List.of(first), List.of(second), List.of());
        doAnswer(call -> {
            scheduler.stop();
            return null;
        }).when(processor).process(first);

        scheduler.poll();

        verify(processor).process(first);
        verify(processor, never()).process(second);
    }
}

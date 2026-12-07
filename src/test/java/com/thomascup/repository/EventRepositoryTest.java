package com.thomascup.repository;

import com.thomascup.model.TrackingEvent;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class EventRepositoryTest {

    @Test
    void saveEvent() {
        EventRepository eventRepository = new EventRepository();
        var event = new TrackingEvent("123", "STARTED", Instant.now());
        var savedEvent = eventRepository.saveEvent(event);
        assertEquals(event, savedEvent);
        assertEquals(List.of(event), eventRepository.getEvents("123"));
    }

    @Test
    void idempotentSaveEvent() {
        EventRepository eventRepository = new EventRepository();
        Instant now = Instant.now();
        var event = new TrackingEvent("123", "STARTED", now);
        assertEquals(event, eventRepository.saveEvent(event));
        var duplicatedEvent = new TrackingEvent("123", "STARTED", now);
        assertEquals(duplicatedEvent, eventRepository.saveEvent(duplicatedEvent));
        assertEquals(1, eventRepository.getEvents("123").size());
    }

    @Test
    void unknownTrackingIdReturnsEmptyList() {
        assertTrue(new EventRepository().getEvents("nope").isEmpty());
    }

    @Test
    void getEventsReturnsSnapshotInInsertionOrder() {
        EventRepository repo = new EventRepository();
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        var a = new TrackingEvent("1", "A", t);
        var b = new TrackingEvent("1", "B", t.plusSeconds(1));
        repo.saveEvent(a);
        repo.saveEvent(b);
        List<TrackingEvent> events = repo.getEvents("1");
        assertEquals(List.of(a, b), events);
        assertThrows(UnsupportedOperationException.class, () -> events.add(a));
    }

    @Test
    void dropsOldestEventWhenPerIdCapExceeded() {
        EventRepository repo = new EventRepository(100, 3, Duration.ofHours(1), System::nanoTime);
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        for (int i = 0; i < 5; i++) {
            repo.saveEvent(new TrackingEvent("1", "S" + i, t.plusSeconds(i)));
        }
        assertEquals(List.of("S2", "S3", "S4"),
                repo.getEvents("1").stream().map(TrackingEvent::status).toList());
    }

    @Test
    void evictsTrackingIdsBeyondMaximum() {
        EventRepository repo = new EventRepository(10, 100, Duration.ofHours(1), System::nanoTime);
        for (int i = 0; i < 50; i++) {
            repo.saveEvent(new TrackingEvent("id-" + i, "S", Instant.now()));
        }
        assertTrue(repo.trackingIdCount() <= 10, "count=" + repo.trackingIdCount());
    }

    @Test
    void expiresIdleTrackingIds() {
        AtomicLong nanos = new AtomicLong();
        EventRepository repo = new EventRepository(100, 100, Duration.ofMinutes(10), nanos::get);
        repo.saveEvent(new TrackingEvent("1", "S", Instant.now()));
        nanos.addAndGet(Duration.ofMinutes(9).toNanos());
        assertEquals(1, repo.getEvents("1").size()); // read resets idle timer
        nanos.addAndGet(Duration.ofMinutes(9).toNanos());
        assertEquals(1, repo.getEvents("1").size());
        nanos.addAndGet(Duration.ofMinutes(11).toNanos());
        assertTrue(repo.getEvents("1").isEmpty());
    }

    @Test
    void concurrentDuplicatesAreStoredOnce() throws Exception {
        EventRepository repo = new EventRepository();
        var event = new TrackingEvent("1", "S", Instant.parse("2026-01-01T00:00:00Z"));
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < 200; i++) {
            pool.submit(() -> { start.await(); return repo.saveEvent(event); });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(1, repo.getEvents("1").size());
    }
}

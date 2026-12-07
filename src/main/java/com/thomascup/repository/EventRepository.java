package com.thomascup.repository;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import com.thomascup.model.TrackingEvent;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Bounded in-memory event store (demo only).
 * <ul>
 *   <li>At most {@code maxTrackingIds} tracking IDs; least-used IDs are evicted beyond that.</li>
 *   <li>A tracking ID not read or written for {@code idleTtl} is dropped.</li>
 *   <li>At most {@code maxEventsPerId} events per ID; the oldest is dropped beyond that.</li>
 * </ul>
 * Each ID's events are an immutable set, replaced atomically on write, so reads never see a partial update.
 */
@Repository
public class EventRepository {
    static final int DEFAULT_MAX_TRACKING_IDS = 10_000;
    static final int DEFAULT_MAX_EVENTS_PER_ID = 1_000;
    static final Duration DEFAULT_IDLE_TTL = Duration.ofHours(1);

    private final Cache<String, Set<TrackingEvent>> events;
    private final int maxEventsPerId;

    public EventRepository() {
        this(DEFAULT_MAX_TRACKING_IDS, DEFAULT_MAX_EVENTS_PER_ID, DEFAULT_IDLE_TTL, Ticker.systemTicker());
    }

    EventRepository(int maxTrackingIds, int maxEventsPerId, Duration idleTtl, Ticker ticker) {
        this.maxEventsPerId = maxEventsPerId;
        this.events = Caffeine.newBuilder()
                .maximumSize(maxTrackingIds)
                .expireAfterAccess(idleTtl)
                .ticker(ticker)
                .executor(Runnable::run) // run maintenance inline: deterministic, no ForkJoinPool tasks
                .build();
    }

    public TrackingEvent saveEvent(TrackingEvent event) {
        events.asMap().compute(event.trackingId(), (id, existing) -> {
            if (existing != null && existing.contains(event)) {
                return existing; // duplicate: keep as-is
            }
            var updated = existing == null ? new LinkedHashSet<TrackingEvent>() : new LinkedHashSet<>(existing);
            updated.add(event);
            if (updated.size() > maxEventsPerId) {
                updated.remove(updated.iterator().next()); // drop the oldest
            }
            return Collections.unmodifiableSet(updated);
        });
        return event;
    }

    public List<TrackingEvent> getEvents(String trackingId) {
        Set<TrackingEvent> stored = events.getIfPresent(trackingId);
        return stored == null ? List.of() : List.copyOf(stored);
    }

    long trackingIdCount() {
        events.cleanUp();
        return events.estimatedSize();
    }
}

package com.thomascup.service;

import com.thomascup.model.MatchResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Sends match results keyed by {@code id:gameNumber}. No in-memory dedup: duplicates are handled by
 * the idempotent producer (retries) and the idempotent DB upsert in {@link MatchResultDbConsumer},
 * which also ignores stale results. That works across replicas and restarts and holds no state.
 */
@Service
@Deprecated // Use MatchHeadProducer instead
public class MatchResultProducer {
    private static final String TOPIC = "thomas-cup-matches";

    @Autowired
    private KafkaTemplate<String, MatchResult> kafkaTemplate;

    public CompletableFuture<SendResult<String, MatchResult>> sendMatchResult(MatchResult matchResult) {
        String key = matchResult.getId() + ":" + matchResult.getGameNumber();
        return kafkaTemplate.send(TOPIC, key, matchResult);
    }
}

package com.thomascup.service;

import com.thomascup.model.MatchHead;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

/**
 * Sends match heads keyed by match id (per-match ordering and partition affinity).
 * No in-memory dedup; see {@link MatchResultProducer} for why.
 */
@Service
public class MatchHeadProducer {
    private static final String TOPIC = "thomas-cup-matches";

    @Autowired
    private KafkaTemplate<String, MatchHead> kafkaTemplate;

    public void sendMatchHead(MatchHead matchHead) {
        kafkaTemplate.send(TOPIC, matchHead.getId(), matchHead);
    }
}

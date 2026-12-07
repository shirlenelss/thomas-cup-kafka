package com.thomascup.controller;

import com.thomascup.mapper.FlexibleJsonMapper;
import com.thomascup.model.TrackingEvent;
import com.thomascup.service.EventService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Validation rules live on {@link TrackingEvent}. {@code /events} enforces them via {@code @Valid}
 * (failures handled in {@link EventExceptionHandler}); {@code /events/flexible} runs the same
 * {@link Validator} after mapping. Both return 400 with {@code {"error": "..."}}.
 */
@RestController
public class EventController {
    private static final Logger log = LoggerFactory.getLogger(EventController.class);
    @Autowired
    private EventService eventService;
    @Autowired
    private FlexibleJsonMapper jsonMapper;
    @Autowired
    private Validator validator;

    @PostMapping("/events")
    public ResponseEntity<?> createEvent(@RequestBody @Valid TrackingEvent event) {
        TrackingEvent saved = eventService.addEvent(event);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping("/events/flexible")
    public ResponseEntity<?> createEventFlexible(@RequestBody Map<String, Object> jsonBody) {
        try {
            TrackingEvent event = jsonMapper.mapToRecord(jsonBody, TrackingEvent.class);

            Set<ConstraintViolation<TrackingEvent>> violations = validator.validate(event);
            if (!violations.isEmpty()) {
                String error = violations.stream()
                        .map(ConstraintViolation::getMessage)
                        .sorted()
                        .collect(Collectors.joining("; "));
                return ResponseEntity.badRequest().body(Map.of("error", error));
            }

            TrackingEvent saved = eventService.addEvent(event);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to process flexible event", e);
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid JSON format"));
        }
    }

}

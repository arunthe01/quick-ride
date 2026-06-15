package com.quickride.notification;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final SimpMessagingTemplate messagingTemplate;

    public void publishRideUpdate(String rideId, String event, Object payload) {
        Map<String, Object> message = new HashMap<>();
        message.put("rideId", rideId);
        message.put("event", event);
        message.put("data", payload);
        message.put("timestamp", System.currentTimeMillis());

        messagingTemplate.convertAndSend("/topic/rides/" + rideId, message);
        messagingTemplate.convertAndSend("/topic/rides", message);
        log.info("Published ride event: {} for ride {}", event, rideId);
    }

    public void publishDriverUpdate(String driverId, String event, Object payload) {
        Map<String, Object> message = new HashMap<>();
        message.put("driverId", driverId);
        message.put("event", event);
        message.put("data", payload);
        message.put("timestamp", System.currentTimeMillis());

        messagingTemplate.convertAndSend("/topic/drivers/" + driverId, message);
        messagingTemplate.convertAndSend("/topic/drivers", message);
        log.info("Published driver event: {} for driver {}", event, driverId);
    }
}

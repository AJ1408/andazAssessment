package com.andaz.assignment.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationSweeper {

    private final RedisTemplate<String, Object> redisTemplate;
    private static final String USER_PENDING_NOTIFS_PATTERN = "user:*:pending_notifs";

    @Scheduled(fixedRate = 300000) // 5 minutes for testing as per assignment
    public void sweepNotifications() {
        Set<String> keys = redisTemplate.keys(USER_PENDING_NOTIFS_PATTERN);
        if (keys == null || keys.isEmpty()) {
            return;
        }

        for (String key : keys) {
            String userId = key.split(":")[1]; // Extract user ID from "user:{id}:pending_notifs"
            
            Long size = redisTemplate.opsForList().size(key);
            if (size != null && size > 0) {
                List<Object> messages = redisTemplate.opsForList().range(key, 0, -1);
                redisTemplate.delete(key);
                
                if (messages != null && !messages.isEmpty()) {
                    int count = messages.size();
                    // Assuming the first message format is "Bot {botId} replied..." we can extract Bot X
                    String firstMessage = (String) messages.get(0);
                    String botPart = "A Bot";
                    if (firstMessage.startsWith("Bot ")) {
                        String[] parts = firstMessage.split(" ");
                        if (parts.length > 1) {
                            botPart = "Bot " + parts[1];
                        }
                    }
                    
                    int othersCount = count - 1;
                    if (othersCount > 0) {
                        log.info("Summarized Push Notification to User {}: {} and {} others interacted with your posts.", userId, botPart, othersCount);
                    } else {
                        log.info("Summarized Push Notification to User {}: {} interacted with your posts.", userId, botPart);
                    }
                }
            }
        }
    }
}

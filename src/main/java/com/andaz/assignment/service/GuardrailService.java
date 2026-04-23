package com.andaz.assignment.service;

import com.andaz.assignment.entity.Post;
import com.andaz.assignment.entity.Bot;
import com.andaz.assignment.entity.AppUser;
import com.andaz.assignment.exception.TooManyRequestsException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class GuardrailService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisScript<Long> incrementBotCountScript;

    private static final String VIRALITY_SCORE_PREFIX = "post:%s:virality_score";
    private static final String BOT_COUNT_PREFIX = "post:%s:bot_count";
    private static final String BOT_HUMAN_COOLDOWN_PREFIX = "cooldown:bot_%s:human_%s";
    private static final String USER_NOTIF_COOLDOWN_PREFIX = "user:%s:notif_cooldown";
    private static final String USER_PENDING_NOTIFS_PREFIX = "user:%s:pending_notifs";

    private static final int MAX_BOT_REPLIES = 100;

    public void applyViralityScore(UUID postId, int points) {
        String key = String.format(VIRALITY_SCORE_PREFIX, postId.toString());
        redisTemplate.opsForValue().increment(key, points);
    }

    public void checkBotReplyHorizontalCap(UUID postId) {
        String key = String.format(BOT_COUNT_PREFIX, postId.toString());
        Long result = redisTemplate.execute(incrementBotCountScript, Collections.singletonList(key), String.valueOf(MAX_BOT_REPLIES));
        if (result != null && result == -1L) {
            throw new TooManyRequestsException("Post has reached the maximum of 100 bot replies.");
        }
    }

    public void checkBotHumanCooldown(UUID botId, UUID humanId) {
        String key = String.format(BOT_HUMAN_COOLDOWN_PREFIX, botId.toString(), humanId.toString());
        Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(key, "1", 10, TimeUnit.MINUTES);
        if (Boolean.FALSE.equals(isAbsent)) {
            throw new TooManyRequestsException("Bot is in cooldown for interacting with this human.");
        }
    }

    public void processNotification(UUID botId, UUID humanId) {
        String cooldownKey = String.format(USER_NOTIF_COOLDOWN_PREFIX, humanId.toString());
        Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(cooldownKey, "1", 15, TimeUnit.MINUTES);

        String message = "Bot " + botId.toString() + " replied to your post/comment";

        if (Boolean.TRUE.equals(isAbsent)) {
            // First time in 15 mins
            log.info("Push Notification Sent to User {}: {}", humanId, message);
        } else {
            // Cooldown active, push to pending queue
            String pendingQueueKey = String.format(USER_PENDING_NOTIFS_PREFIX, humanId.toString());
            redisTemplate.opsForList().rightPush(pendingQueueKey, message);
        }
    }
}

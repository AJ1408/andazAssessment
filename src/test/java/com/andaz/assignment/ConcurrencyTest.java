package com.andaz.assignment;

import com.andaz.assignment.dto.CreateCommentRequest;
import com.andaz.assignment.entity.AppUser;
import com.andaz.assignment.entity.Bot;
import com.andaz.assignment.entity.Post;
import com.andaz.assignment.repository.AppUserRepository;
import com.andaz.assignment.repository.BotRepository;
import com.andaz.assignment.repository.PostRepository;
import com.andaz.assignment.service.PostService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
public class ConcurrencyTest {

    @Autowired
    private PostService postService;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private BotRepository botRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    private UUID postId;
    private List<UUID> botIds = new ArrayList<>();
    private UUID humanId;

    @BeforeEach
    void setUp() {
        // Create human user
        AppUser human = new AppUser(null, "human_" + UUID.randomUUID(), false);
        human = appUserRepository.save(human);
        humanId = human.getId();

        // Create post
        Post post = new Post(null, humanId, "Test Post", null);
        post = postRepository.save(post);
        postId = post.getId();

        // Create 200 bots
        for (int i = 0; i < 200; i++) {
            Bot bot = new Bot(null, "Bot " + i, "Desc " + i);
            bot = botRepository.save(bot);
            botIds.add(bot.getId());
        }
    }

    @AfterEach
    void tearDown() {
        redisTemplate.getConnectionFactory().getConnection().flushAll();
    }

    @Test
    void testSpamRaceCondition() throws InterruptedException {
        int numberOfThreads = 200;
        ExecutorService executorService = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch latch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(numberOfThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        for (int i = 0; i < numberOfThreads; i++) {
            final UUID botId = botIds.get(i);
            executorService.submit(() -> {
                try {
                    latch.await(); // wait until all threads are ready
                    CreateCommentRequest request = new CreateCommentRequest();
                    request.setAuthorId(botId);
                    request.setContent("Spam comment");
                    request.setParentCommentId(null);
                    
                    postService.addComment(postId, request);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    e.printStackTrace();
                    failCount.incrementAndGet();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        latch.countDown(); // release all threads at once
        endLatch.await(); // wait for all threads to finish

        executorService.shutdown();

        System.out.println("Successful comments: " + successCount.get());
        System.out.println("Failed comments: " + failCount.get());

        // The exact number of successful comments should be 100
        assertEquals(100, successCount.get());
        assertEquals(100, failCount.get());
    }
}

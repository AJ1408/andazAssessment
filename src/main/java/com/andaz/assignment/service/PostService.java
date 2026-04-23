package com.andaz.assignment.service;

import com.andaz.assignment.dto.CreateCommentRequest;
import com.andaz.assignment.dto.CreatePostRequest;
import com.andaz.assignment.dto.LikeRequest;
import com.andaz.assignment.entity.AppUser;
import com.andaz.assignment.entity.Bot;
import com.andaz.assignment.entity.Comment;
import com.andaz.assignment.entity.Post;
import com.andaz.assignment.exception.BadRequestException;
import com.andaz.assignment.repository.AppUserRepository;
import com.andaz.assignment.repository.BotRepository;
import com.andaz.assignment.repository.CommentRepository;
import com.andaz.assignment.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final AppUserRepository appUserRepository;
    private final BotRepository botRepository;
    private final GuardrailService guardrailService;

    @Transactional
    public Post createPost(CreatePostRequest request) {
        // Validate author exists
        boolean isHuman = appUserRepository.existsById(request.getAuthorId());
        boolean isBot = botRepository.existsById(request.getAuthorId());

        if (!isHuman && !isBot) {
            throw new BadRequestException("Author not found");
        }

        Post post = Post.builder()
                .authorId(request.getAuthorId())
                .content(request.getContent())
                .build();
        return postRepository.save(post);
    }

    @Transactional
    public Comment addComment(UUID postId, CreateCommentRequest request) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new BadRequestException("Post not found"));

        UUID authorId = request.getAuthorId();
        Optional<AppUser> humanAuthor = appUserRepository.findById(authorId);
        Optional<Bot> botAuthor = botRepository.findById(authorId);

        if (humanAuthor.isEmpty() && botAuthor.isEmpty()) {
            throw new BadRequestException("Author not found");
        }

        boolean isBot = botAuthor.isPresent();
        int parentDepth = 0;
        UUID humanToNotify = null;

        // Check parent comment if exists
        if (request.getParentCommentId() != null) {
            Comment parentComment = commentRepository.findById(request.getParentCommentId())
                    .orElseThrow(() -> new BadRequestException("Parent comment not found"));
            
            if (!parentComment.getPostId().equals(postId)) {
                throw new BadRequestException("Parent comment does not belong to this post");
            }
            
            parentDepth = parentComment.getDepthLevel();
            
            if (parentDepth >= 20) {
                throw new BadRequestException("Comment thread cannot go deeper than 20 levels.");
            }

            // Identify if parent author is human to notify them
            if (isBot) {
                if (appUserRepository.existsById(parentComment.getAuthorId())) {
                    humanToNotify = parentComment.getAuthorId();
                }
            }
        } else {
            // Replying to post
            if (isBot && appUserRepository.existsById(post.getAuthorId())) {
                humanToNotify = post.getAuthorId();
            }
        }

        // Apply Guardrails for Bots
        if (isBot) {
            guardrailService.checkBotReplyHorizontalCap(postId);
            
            if (humanToNotify != null) {
                guardrailService.checkBotHumanCooldown(authorId, humanToNotify);
                guardrailService.processNotification(authorId, humanToNotify);
            }
            guardrailService.applyViralityScore(postId, 1);
        } else {
            // Human points
            guardrailService.applyViralityScore(postId, 50);
        }

        Comment comment = Comment.builder()
                .postId(postId)
                .authorId(authorId)
                .content(request.getContent())
                .depthLevel(parentDepth + 1)
                .build();

        return commentRepository.save(comment);
    }

    @Transactional
    public void likePost(UUID postId, LikeRequest request) {
        if (!postRepository.existsById(postId)) {
            throw new BadRequestException("Post not found");
        }
        
        if (!appUserRepository.existsById(request.getUserId())) {
            throw new BadRequestException("User not found or only humans can like");
        }

        guardrailService.applyViralityScore(postId, 20);
    }
}

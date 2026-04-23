package com.andaz.assignment.controller;

import com.andaz.assignment.dto.CreateCommentRequest;
import com.andaz.assignment.dto.CreatePostRequest;
import com.andaz.assignment.dto.LikeRequest;
import com.andaz.assignment.entity.Comment;
import com.andaz.assignment.entity.Post;
import com.andaz.assignment.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @PostMapping
    public ResponseEntity<Post> createPost(@RequestBody CreatePostRequest request) {
        Post post = postService.createPost(request);
        return new ResponseEntity<>(post, HttpStatus.CREATED);
    }

    @PostMapping("/{postId}/comments")
    public ResponseEntity<Comment> addComment(
            @PathVariable UUID postId,
            @RequestBody CreateCommentRequest request) {
        Comment comment = postService.addComment(postId, request);
        return new ResponseEntity<>(comment, HttpStatus.CREATED);
    }

    @PostMapping("/{postId}/like")
    public ResponseEntity<Void> likePost(
            @PathVariable UUID postId,
            @RequestBody LikeRequest request) {
        postService.likePost(postId, request);
        return ResponseEntity.ok().build();
    }
}

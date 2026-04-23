package com.andaz.assignment.dto;

import lombok.Data;
import java.util.UUID;

@Data
public class CreateCommentRequest {
    private UUID authorId;
    private String content;
    private UUID parentCommentId; // null if replying directly to the post
}

package com.andaz.assignment.dto;

import lombok.Data;
import java.util.UUID;

@Data
public class CreatePostRequest {
    private UUID authorId;
    private String content;
}

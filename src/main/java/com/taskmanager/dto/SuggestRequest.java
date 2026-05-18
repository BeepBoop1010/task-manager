package com.taskmanager.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SuggestRequest {

    @NotBlank(message = "Description must not be blank")
    private String description;
}

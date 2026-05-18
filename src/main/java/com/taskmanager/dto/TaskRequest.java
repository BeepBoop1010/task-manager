package com.taskmanager.dto;

import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class TaskRequest {

    @NotBlank(message = "Title must not be blank")
    private String title;

    private String description;

    private LocalDate dueDate;

    @NotNull(message = "Priority must not be null")
    private Priority priority;

    @NotNull(message = "Status must not be null")
    private Status status;
}

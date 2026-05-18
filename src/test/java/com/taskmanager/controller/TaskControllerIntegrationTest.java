package com.taskmanager.controller;

import com.taskmanager.dto.TaskResponse;
import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import com.taskmanager.model.Task;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.service.AiSuggestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("TaskController integration tests")
class TaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @MockBean
    private AiSuggestionService aiSuggestionService;

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private Task savedTask(String title, Priority priority, Status status) {
        return taskRepository.save(Task.builder()
                .title(title)
                .description("A test task")
                .dueDate(LocalDate.of(2026, 12, 31))
                .priority(priority)
                .status(status)
                .build());
    }

    private static final String VALID_TASK_JSON = """
            {
              "title": "Fix login bug",
              "description": "Login button broken on mobile",
              "dueDate": "2026-12-31",
              "priority": "HIGH",
              "status": "TODO"
            }
            """;

    // ── GET /api/tasks ────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/tasks returns 200 with empty array when no tasks exist")
    void getAllTasks_returns200WithEmptyArray_initially() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("GET /api/tasks returns all persisted tasks")
    void getAllTasks_returns200WithAllTasks_whenTasksExist() throws Exception {
        savedTask("Task A", Priority.HIGH, Status.TODO);
        savedTask("Task B", Priority.LOW,  Status.DONE);

        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Task A"))
                .andExpect(jsonPath("$[1].title").value("Task B"));
    }

    // ── POST /api/tasks ───────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/tasks returns 201 and the created task")
    void createTask_returns201AndTask_withValidBody() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_TASK_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Fix login bug"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.dueDate").value("2026-12-31"));
    }

    @Test
    @DisplayName("POST /api/tasks returns 400 when title is blank")
    void createTask_returns400_whenTitleIsBlank() throws Exception {
        String body = """
                {
                  "title": "",
                  "priority": "HIGH",
                  "status": "TODO"
                }
                """;

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());
    }

    @Test
    @DisplayName("POST /api/tasks returns 400 when priority is missing")
    void createTask_returns400_whenPriorityIsNull() throws Exception {
        String body = """
                {
                  "title": "Some task",
                  "status": "TODO"
                }
                """;

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.priority").exists());
    }

    // ── GET /api/tasks/{id} ───────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/tasks/{id} returns 200 and the task when it exists")
    void getTaskById_returns200AndTask_whenExists() throws Exception {
        Task task = savedTask("Read a book", Priority.LOW, Status.IN_PROGRESS);

        mockMvc.perform(get("/api/tasks/{id}", task.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(task.getId()))
                .andExpect(jsonPath("$.title").value("Read a book"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("GET /api/tasks/{id} returns 404 when task does not exist")
    void getTaskById_returns404_whenNotFound() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}", 999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("999")));
    }

    // ── PUT /api/tasks/{id} ───────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /api/tasks/{id} returns 200 with updated fields")
    void updateTask_returns200WithUpdatedTask_whenExists() throws Exception {
        Task task = savedTask("Old title", Priority.LOW, Status.TODO);

        String updateBody = """
                {
                  "title": "New title",
                  "description": "Updated description",
                  "dueDate": "2027-01-15",
                  "priority": "MEDIUM",
                  "status": "IN_PROGRESS"
                }
                """;

        mockMvc.perform(put("/api/tasks/{id}", task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(task.getId()))
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("PUT /api/tasks/{id} returns 404 when task does not exist")
    void updateTask_returns404_whenNotFound() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", 999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_TASK_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("999")));
    }

    // ── DELETE /api/tasks/{id} ────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/tasks/{id} returns 204 and removes the task")
    void deleteTask_returns204_andRemovesTask_whenExists() throws Exception {
        Task task = savedTask("Task to delete", Priority.MEDIUM, Status.DONE);

        mockMvc.perform(delete("/api/tasks/{id}", task.getId()))
                .andExpect(status().isNoContent());

        // Verify it's actually gone
        mockMvc.perform(get("/api/tasks/{id}", task.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/tasks/{id} returns 404 when task does not exist")
    void deleteTask_returns404_whenNotFound() throws Exception {
        mockMvc.perform(delete("/api/tasks/{id}", 999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("999")));
    }

    // ── POST /api/tasks/suggest ───────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/tasks/suggest returns 200 with AI-structured task, no real Groq call made")
    void suggestTask_returns200WithStructuredTask_usingMockedService() throws Exception {
        TaskResponse mocked = TaskResponse.builder()
                .title("Submit quarterly report")
                .description("Complete and submit the Q2 financial report to the finance team")
                .dueDate(LocalDate.of(2026, 5, 23))
                .priority(Priority.HIGH)
                .status(Status.TODO)
                .build();
        when(aiSuggestionService.suggest(anyString())).thenReturn(mocked);

        mockMvc.perform(post("/api/tasks/suggest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\": \"remind me to submit the quarterly report before Friday, it's urgent\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Submit quarterly report"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.dueDate").value("2026-05-23"))
                .andExpect(jsonPath("$.id").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/tasks/suggest returns 400 when description is blank")
    void suggestTask_returns400_whenDescriptionIsBlank() throws Exception {
        mockMvc.perform(post("/api/tasks/suggest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.description").exists());
    }
}

package com.taskmanager.service;

import com.taskmanager.dto.TaskRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.model.Priority;
import com.taskmanager.model.Status;
import com.taskmanager.model.Task;
import com.taskmanager.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TaskService unit tests")
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private TaskService taskService;

    // ── Shared test fixtures ──────────────────────────────────────────────────

    private static final Long   TASK_ID     = 1L;
    private static final String TITLE       = "Fix login bug";
    private static final String DESCRIPTION = "Login button broken on mobile";
    private static final LocalDate DUE_DATE = LocalDate.of(2026, 6, 30);
    private static final Priority PRIORITY  = Priority.HIGH;
    private static final Status   STATUS    = Status.TODO;

    private Task sampleTask;
    private TaskRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleTask = Task.builder()
                .id(TASK_ID)
                .title(TITLE)
                .description(DESCRIPTION)
                .dueDate(DUE_DATE)
                .priority(PRIORITY)
                .status(STATUS)
                .build();

        sampleRequest = new TaskRequest();
        sampleRequest.setTitle(TITLE);
        sampleRequest.setDescription(DESCRIPTION);
        sampleRequest.setDueDate(DUE_DATE);
        sampleRequest.setPriority(PRIORITY);
        sampleRequest.setStatus(STATUS);
    }

    // ── getAllTasks ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("getAllTasks returns empty list when repository is empty")
    void getAllTasks_returnsEmptyList_whenNoTasks() {
        when(taskRepository.findAll()).thenReturn(List.of());

        List<TaskResponse> result = taskService.getAllTasks();

        assertThat(result).isEmpty();
        verify(taskRepository).findAll();
    }

    @Test
    @DisplayName("getAllTasks returns correctly mapped list of TaskResponses")
    void getAllTasks_returnsMappedList_whenTasksExist() {
        Task second = Task.builder()
                .id(2L).title("Write docs").description(null)
                .dueDate(null).priority(Priority.LOW).status(Status.DONE)
                .build();
        when(taskRepository.findAll()).thenReturn(List.of(sampleTask, second));

        List<TaskResponse> result = taskService.getAllTasks();

        assertThat(result).hasSize(2);

        TaskResponse first = result.get(0);
        assertThat(first.getId()).isEqualTo(TASK_ID);
        assertThat(first.getTitle()).isEqualTo(TITLE);
        assertThat(first.getDescription()).isEqualTo(DESCRIPTION);
        assertThat(first.getDueDate()).isEqualTo(DUE_DATE);
        assertThat(first.getPriority()).isEqualTo(PRIORITY);
        assertThat(first.getStatus()).isEqualTo(STATUS);

        assertThat(result.get(1).getId()).isEqualTo(2L);
    }

    // ── getTaskById ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("getTaskById returns correct response when task exists")
    void getTaskById_returnsResponse_whenFound() {
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(sampleTask));

        TaskResponse response = taskService.getTaskById(TASK_ID);

        assertThat(response.getId()).isEqualTo(TASK_ID);
        assertThat(response.getTitle()).isEqualTo(TITLE);
        assertThat(response.getPriority()).isEqualTo(PRIORITY);
        assertThat(response.getStatus()).isEqualTo(STATUS);
        verify(taskRepository).findById(TASK_ID);
    }

    @Test
    @DisplayName("getTaskById throws TaskNotFoundException when task does not exist")
    void getTaskById_throwsNotFoundException_whenNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.getTaskById(99L))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ── createTask ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("createTask maps request fields onto entity and returns saved response")
    void createTask_savesCorrectEntityAndReturnsResponse() {
        when(taskRepository.save(any(Task.class))).thenReturn(sampleTask);

        TaskResponse response = taskService.createTask(sampleRequest);

        // Verify the entity passed to save() carries the right values
        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(captor.capture());
        Task captured = captor.getValue();
        assertThat(captured.getTitle()).isEqualTo(TITLE);
        assertThat(captured.getDescription()).isEqualTo(DESCRIPTION);
        assertThat(captured.getDueDate()).isEqualTo(DUE_DATE);
        assertThat(captured.getPriority()).isEqualTo(PRIORITY);
        assertThat(captured.getStatus()).isEqualTo(STATUS);
        assertThat(captured.getId()).isNull(); // no id before save

        // Verify the response maps from the saved entity
        assertThat(response.getId()).isEqualTo(TASK_ID);
        assertThat(response.getTitle()).isEqualTo(TITLE);
    }

    // ── updateTask ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("updateTask applies all changed fields and returns updated response")
    void updateTask_updatesAllFields_andReturnsResponse() {
        TaskRequest updateRequest = new TaskRequest();
        updateRequest.setTitle("Updated title");
        updateRequest.setDescription("Updated description");
        updateRequest.setDueDate(LocalDate.of(2026, 9, 15));
        updateRequest.setPriority(Priority.MEDIUM);
        updateRequest.setStatus(Status.IN_PROGRESS);

        Task updatedTask = Task.builder()
                .id(TASK_ID)
                .title("Updated title")
                .description("Updated description")
                .dueDate(LocalDate.of(2026, 9, 15))
                .priority(Priority.MEDIUM)
                .status(Status.IN_PROGRESS)
                .build();

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(sampleTask));
        when(taskRepository.save(any(Task.class))).thenReturn(updatedTask);

        TaskResponse response = taskService.updateTask(TASK_ID, updateRequest);

        assertThat(response.getTitle()).isEqualTo("Updated title");
        assertThat(response.getDescription()).isEqualTo("Updated description");
        assertThat(response.getPriority()).isEqualTo(Priority.MEDIUM);
        assertThat(response.getStatus()).isEqualTo(Status.IN_PROGRESS);
        verify(taskRepository).findById(TASK_ID);
        verify(taskRepository).save(any(Task.class));
    }

    @Test
    @DisplayName("updateTask throws TaskNotFoundException when task does not exist")
    void updateTask_throwsNotFoundException_whenNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.updateTask(99L, sampleRequest))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("99");

        verify(taskRepository, never()).save(any());
    }

    // ── deleteTask ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteTask calls deleteById when task exists")
    void deleteTask_deletesSuccessfully_whenExists() {
        when(taskRepository.existsById(TASK_ID)).thenReturn(true);

        taskService.deleteTask(TASK_ID);

        verify(taskRepository).existsById(TASK_ID);
        verify(taskRepository).deleteById(TASK_ID);
    }

    @Test
    @DisplayName("deleteTask throws TaskNotFoundException and never calls deleteById when task absent")
    void deleteTask_throwsNotFoundException_andDoesNotDelete_whenNotFound() {
        when(taskRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> taskService.deleteTask(99L))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("99");

        verify(taskRepository, never()).deleteById(any());
    }
}

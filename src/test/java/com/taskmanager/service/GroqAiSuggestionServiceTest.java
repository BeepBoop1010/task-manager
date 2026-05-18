package com.taskmanager.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmanager.exception.GroqApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

/**
 * Unit tests for GroqAiSuggestionService.
 *
 * Full end-to-end coverage of the suggest() path (API call → JSON parse → TaskResponse)
 * is provided by TaskControllerIntegrationTest, which exercises the entire stack
 * with a @MockBean replacing the real Groq call.
 *
 * These tests focus on the two failure paths that can be isolated without
 * constructing the private inner ChatResponse records:
 *   1. A RestClientException (network / HTTP error) must become a GroqApiException.
 *   2. A null response from the RestClient must become a GroqApiException.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("GroqAiSuggestionService unit tests")
class GroqAiSuggestionServiceTest {

    @Mock
    private RestClient groqRestClient;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private RestClient.RequestBodyUriSpec uriSpec;

    @Mock
    private RestClient.RequestBodySpec bodySpec;

    @Mock
    private RestClient.ResponseSpec responseSpec;

    private GroqAiSuggestionService groqAiSuggestionService;

    @BeforeEach
    void setUp() {
        groqAiSuggestionService = new GroqAiSuggestionService(groqRestClient, objectMapper);
        ReflectionTestUtils.setField(groqAiSuggestionService, "apiUrl",
                "https://api.groq.com/openai/v1/chat/completions");
        ReflectionTestUtils.setField(groqAiSuggestionService, "model",
                "llama-3.1-8b-instant");
    }

    @Test
    @DisplayName("Service bean is created successfully")
    void contextLoads() {
        assertThat(groqAiSuggestionService).isNotNull();
    }

    @Test
    @DisplayName("suggest() wraps RestClientException in GroqApiException")
    void suggest_throwsGroqApiException_whenRestClientFails() {
        when(groqRestClient.post()).thenThrow(new ResourceAccessException("Connection refused"));

        assertThatThrownBy(() -> groqAiSuggestionService.suggest("Buy milk"))
                .isInstanceOf(GroqApiException.class)
                .hasMessageContaining("Groq API call failed");
    }

    @Test
    @DisplayName("suggest() throws GroqApiException when Groq returns a null body")
    @SuppressWarnings("unchecked")
    void suggest_throwsGroqApiException_whenResponseBodyIsNull() {
        // doReturn().when() avoids calling the actual method during stub registration,
        // which prevents the overload-resolution / null-capture issue that any() triggers
        // with RestClient's multiple body() overloads under Mockito strict stubbing.
        doReturn(uriSpec).when(groqRestClient).post();
        doReturn(bodySpec).when(uriSpec).uri(anyString());
        doReturn(bodySpec).when(bodySpec).body(any(Object.class));
        doReturn(responseSpec).when(bodySpec).retrieve();
        doReturn(null).when(responseSpec).body(any(Class.class));

        assertThatThrownBy(() -> groqAiSuggestionService.suggest("Buy milk"))
                .isInstanceOf(GroqApiException.class)
                .hasMessageContaining("empty");
    }
}

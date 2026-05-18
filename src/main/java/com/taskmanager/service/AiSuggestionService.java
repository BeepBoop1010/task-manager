package com.taskmanager.service;

import com.taskmanager.dto.TaskResponse;

public interface AiSuggestionService {

    /**
     * Accepts a plain-English prompt and returns a structured task suggestion.
     * The suggestion is NOT persisted — callers decide whether to save it.
     */
    TaskResponse suggest(String prompt);
}

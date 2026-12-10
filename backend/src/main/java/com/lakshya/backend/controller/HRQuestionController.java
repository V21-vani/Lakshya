package com.lakshya.backend.controller;

import com.lakshya.backend.model.HRQuestion;
import com.lakshya.backend.repository.HRQuestionRepository;
import com.lakshya.backend.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/hr-questions")
public class HRQuestionController {

    @Autowired
    private HRQuestionRepository hrQuestionRepository;

    @Autowired
    private UserService userService;

    @Operation(
            summary = "Create a new HR question",
            description = "Admin/mentor can create a new HR interview-prep question"
    )
    @ApiResponse(
            responseCode = "201",
            description = "HR question created successfully",
            content = @Content(schema = @Schema(implementation = HRQuestion.class))
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping
    public ResponseEntity<HRQuestion> createHRQuestion(@Valid @RequestBody HRQuestion question) {
        // Set the creator as the current user
        question.setCreatedBy(userService.getCurrentUser());
        HRQuestion savedQuestion = hrQuestionRepository.save(question);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedQuestion);
    }

    @Operation(
            summary = "Get all active HR questions",
            description = "Fetch all active HR questions, optionally filtered by category"
    )
    @ApiResponse(
            responseCode = "200",
            description = "List of HR questions",
            content = @Content(schema = @Schema(implementation = HRQuestion.class))
    )
    @GetMapping
    public ResponseEntity<List<HRQuestion>> getAllHRQuestions(
            @RequestParam(required = false) String category) {
        if (category != null) {
            List<HRQuestion> questions = hrQuestionRepository.findByCategory(category);
            return ResponseEntity.ok(questions);
        }
        List<HRQuestion> questions = hrQuestionRepository.findAllActiveOrderByCreatedDesc();
        return ResponseEntity.ok(questions);
    }

    @Operation(
            summary = "Get HR question by ID",
            description = "Fetch a specific HR question by its ID"
    )
    @ApiResponse(
            responseCode = "200",
            description = "HR question found",
            content = @Content(schema = @Schema(implementation = HRQuestion.class))
    )
    @GetMapping("/{id}")
    public ResponseEntity<HRQuestion> getHRQuestionById(@PathVariable Long id) {
        Optional<HRQuestion> question = hrQuestionRepository.findById(id);
        return question.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(
            summary = "Update an HR question",
            description = "Admin/mentor can update HR question details"
    )
    @ApiResponse(
            responseCode = "200",
            description = "HR question updated successfully"
    )
    @PatchMapping("/{id}")
    public ResponseEntity<HRQuestion> updateHRQuestion(@PathVariable Long id,
                                                        @Valid @RequestBody HRQuestion questionDetails) {
        return hrQuestionRepository.findById(id).map(question -> {
            question.setQuestion(questionDetails.getQuestion());
            question.setCategory(questionDetails.getCategory());
            question.setGuidance(questionDetails.getGuidance());
            question.setAnswerPointers(questionDetails.getAnswerPointers());
            HRQuestion updatedQuestion = hrQuestionRepository.save(question);
            return ResponseEntity.ok(updatedQuestion);
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(
            summary = "Delete an HR question",
            description = "Admin/mentor can delete an HR question"
    )
    @ApiResponse(
            responseCode = "204",
            description = "HR question deleted successfully"
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteHRQuestion(@PathVariable Long id) {
        return hrQuestionRepository.findById(id).map(question -> {
            hrQuestionRepository.delete(question);
            return ResponseEntity.noContent().<Void>build();
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }
}

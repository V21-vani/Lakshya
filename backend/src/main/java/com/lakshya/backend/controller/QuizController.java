package com.lakshya.backend.controller;

import com.lakshya.backend.model.Quiz;
import com.lakshya.backend.model.QuizAttempt;
import com.lakshya.backend.model.QuizQuestion;
import com.lakshya.backend.repository.QuizRepository;
import com.lakshya.backend.repository.QuizAttemptRepository;
import com.lakshya.backend.repository.QuizQuestionRepository;
import com.lakshya.backend.service.UserService;
import com.lakshya.backend.util.QuizQuestionValidation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import com.lakshya.backend.model.User;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/quizzes")
public class QuizController {

    @Autowired
    private QuizRepository quizRepository;

    @Autowired
    private QuizAttemptRepository quizAttemptRepository;

    @Autowired
    private QuizQuestionRepository quizQuestionRepository;

    @Autowired
    private UserService userService;

    @Operation(
            summary = "Create a new quiz",
            description = "Admin/mentor can create a new quiz for students"
    )
    @ApiResponse(
            responseCode = "201",
            description = "Quiz created successfully"
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping
    public ResponseEntity<Quiz> createQuiz(@RequestBody Quiz quiz) {
        quiz.setCreatedBy(userService.getCurrentUser());
        quiz.setTotalQuestions(0);
        Quiz savedQuiz = quizRepository.save(quiz);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedQuiz);
    }

    @Operation(
            summary = "Get all active quizzes",
            description = "Fetch all active quizzes"
    )
    @ApiResponse(
            responseCode = "200",
            description = "List of quizzes",
            content = @Content(schema = @Schema(implementation = Quiz.class))
    )
    @GetMapping
    public ResponseEntity<List<Quiz>> getAllQuizzes() {
        List<Quiz> quizzes = quizRepository.findAllActive();
        return ResponseEntity.ok(quizzes);
    }

    @Operation(
            summary = "Get quiz by ID",
            description = "Fetch a specific quiz by its ID"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Quiz found",
            content = @Content(schema = @Schema(implementation = Quiz.class))
    )
    @GetMapping("/{id}")
    public ResponseEntity<Quiz> getQuizById(@PathVariable Long id) {
        Optional<Quiz> quiz = quizRepository.findById(id);
        return quiz.map(ResponseEntity::ok).orElseGet(() ->
                ResponseEntity.notFound().build());
    }

    @Operation(
            summary = "Submit quiz attempt",
            description = "Student submits a quiz attempt"
    )
    @ApiResponse(
            responseCode = "201",
            description = "Quiz attempt created successfully"
    )
    @PostMapping("/{quizId}/attempt")
    public ResponseEntity<QuizAttempt> submitQuizAttempt(
            @PathVariable Long quizId,
            @RequestParam Integer scoreObtained,
            @RequestParam Integer timeTakenMinutes,
            @RequestParam String answersJson) {
        
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new RuntimeException("Quiz not found"));
        
        User student = userService.getCurrentUser();
        
        QuizAttempt attempt = new QuizAttempt();
        attempt.setStudent(student);
        attempt.setQuiz(quiz);
        attempt.setScoreObtained((double) scoreObtained);
        attempt.setMaxScore(quiz.getTotalQuestions() != null
                ? quiz.getTotalQuestions().doubleValue() : quiz.getPassingScore());
        attempt.setTimeTakenMinutes(timeTakenMinutes);
        attempt.setAnswersJson(answersJson);
        attempt.setStatus("COMPLETED");
        
        QuizAttempt savedAttempt = quizAttemptRepository.save(attempt);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedAttempt);
    }

    @Operation(
            summary = "Get quiz attempts by student",
            description = "View all quiz attempts by a student"
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/student/{studentId}/attempts")
    public ResponseEntity<List<QuizAttempt>> getAttemptsByStudent(@PathVariable Long studentId) {
        userService.requireSelfOrStaff(studentId);
        List<QuizAttempt> attempts = quizAttemptRepository.findByStudentId(studentId);
        return ResponseEntity.ok(attempts);
    }

    @Operation(
            summary = "Get quiz attempts by quiz",
            description = "View all attempts for a specific quiz"
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/{quizId}/attempts")
    public ResponseEntity<List<QuizAttempt>> getAttemptsByQuiz(@PathVariable Long quizId) {
        List<QuizAttempt> attempts = quizAttemptRepository.findByQuizId(quizId);
        return ResponseEntity.ok(attempts);
    }

    @Operation(
            summary = "Get quiz questions",
            description = "Fetch all questions for a quiz, ordered by their position"
    )
    @ApiResponse(
            responseCode = "200",
            description = "List of quiz questions",
            content = @Content(schema = @Schema(implementation = QuizQuestion.class))
    )
    @GetMapping("/{quizId}/questions")
    public ResponseEntity<List<QuizQuestion>> getQuestions(@PathVariable Long quizId) {
        List<QuizQuestion> questions = quizQuestionRepository.findByQuizIdOrderByOrderIndexAsc(quizId);
        return ResponseEntity.ok(questions);
    }

    @Operation(
            summary = "Add a question to a quiz",
            description = "Admin/mentor can add a question to an existing quiz"
    )
    @ApiResponse(
            responseCode = "201",
            description = "Quiz question created successfully"
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping("/{quizId}/questions")
    public ResponseEntity<QuizQuestion> addQuestion(@PathVariable Long quizId,
                                                      @Valid @RequestBody QuizQuestion question) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new RuntimeException("Quiz not found"));

        QuizQuestionValidation.validateCorrectOptionIndex(question.getOptionsJson(), question.getCorrectOptionIndex());

        question.setQuiz(quiz);
        question.setOrderIndex((int) quizQuestionRepository.countByQuizId(quizId));
        QuizQuestion savedQuestion = quizQuestionRepository.save(question);

        quiz.setTotalQuestions((int) quizQuestionRepository.countByQuizId(quizId));
        quizRepository.save(quiz);

        return ResponseEntity.status(HttpStatus.CREATED).body(savedQuestion);
    }

    @Operation(
            summary = "Update a quiz question",
            description = "Admin/mentor can update a question's details"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Quiz question updated successfully"
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @PatchMapping("/{quizId}/questions/{questionId}")
    public ResponseEntity<QuizQuestion> updateQuestion(@PathVariable Long quizId,
                                                         @PathVariable Long questionId,
                                                         @Valid @RequestBody QuizQuestion details) {
        return quizQuestionRepository.findById(questionId)
                .filter(q -> q.getQuiz().getId().equals(quizId))
                .map(question -> {
                    QuizQuestionValidation.validateCorrectOptionIndex(details.getOptionsJson(), details.getCorrectOptionIndex());

                    question.setQuestionText(details.getQuestionText());
                    question.setOptionsJson(details.getOptionsJson());
                    question.setCorrectOptionIndex(details.getCorrectOptionIndex());
                    question.setExplanation(details.getExplanation());
                    QuizQuestion updatedQuestion = quizQuestionRepository.save(question);
                    return ResponseEntity.ok(updatedQuestion);
                }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(
            summary = "Delete a quiz question",
            description = "Admin/mentor can delete a question from a quiz"
    )
    @ApiResponse(
            responseCode = "204",
            description = "Quiz question deleted successfully"
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @DeleteMapping("/{quizId}/questions/{questionId}")
    public ResponseEntity<Void> deleteQuestion(@PathVariable Long quizId, @PathVariable Long questionId) {
        return quizQuestionRepository.findById(questionId)
                .filter(q -> q.getQuiz().getId().equals(quizId))
                .map(question -> {
                    quizQuestionRepository.delete(question);

                    Quiz quiz = quizRepository.findById(quizId)
                            .orElseThrow(() -> new RuntimeException("Quiz not found"));
                    quiz.setTotalQuestions((int) quizQuestionRepository.countByQuizId(quizId));
                    quizRepository.save(quiz);

                    return ResponseEntity.noContent().<Void>build();
                }).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
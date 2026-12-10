package com.lakshya.backend.seed;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lakshya.backend.dto.TestCase;
import com.lakshya.backend.model.*;
import com.lakshya.backend.repository.*;
import com.lakshya.backend.util.TestCaseJson;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Seeds demo data on first start (only when the users table is empty).
 * Demo logins: admin / mentor1 / student1, all with password "password123".
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeedDataLoader implements ApplicationRunner {

    static final String DEMO_PASSWORD = "password123";

    private final UserRepository userRepository;
    private final CodingProblemRepository problemRepository;
    private final PlacementDriveRepository driveRepository;
    private final QuizRepository quizRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final HRQuestionRepository hrQuestionRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        String hash = passwordEncoder.encode(DEMO_PASSWORD);

        User admin = user("admin", "admin@lakshya.edu", "ADMIN", hash, true);
        user("mentor1", "mentor1@lakshya.edu", "MENTOR", hash, true);
        user("student1", "student1@lakshya.edu", "STUDENT", hash, false);

        seedCodingProblems(admin);

        PlacementDrive drive = new PlacementDrive();
        drive.setCompanyName("Acme Technologies");
        drive.setJobTitle("Software Engineer Intern");
        drive.setJobDescription("Summer internship for final-year students.");
        drive.setRequiredTechStacks("[\"Java\", \"Spring Boot\", \"SQL\"]");
        drive.setMinimumScore(60.0);
        drive.setApplicationDeadline(LocalDateTime.now().plusDays(30));
        drive.setCreatedBy(admin);
        driveRepository.save(drive);

        seedQuizzesAndQuestions(admin);

        seedHrQuestions(admin);

        log.info("Seeded demo data. Logins: admin / mentor1 / student1 (password: {})", DEMO_PASSWORD);
    }

    /**
     * Reads the quiz/question content from classpath:seed/quiz_questions.json
     * (originally hardcoded in the frontend's sampleData.js) and persists each
     * quiz plus its questions, converting each question's options array into
     * the stored optionsJson string via objectMapper.writeValueAsString.
     */
    private void seedQuizzesAndQuestions(User admin) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ClassPathResource resource = new ClassPathResource("seed/quiz_questions.json");
            List<SeedQuiz> seedQuizzes = mapper.readValue(
                    resource.getInputStream(),
                    mapper.getTypeFactory().constructCollectionType(List.class, SeedQuiz.class));

            int totalQuestionsSeeded = 0;
            for (SeedQuiz sq : seedQuizzes) {
                Quiz quiz = new Quiz();
                quiz.setTitle(sq.title());
                quiz.setDescription(sq.description());
                quiz.setDurationMinutes(sq.durationMinutes());
                quiz.setTotalQuestions(sq.questions().size());
                quiz.setPassingScore(sq.passingScore());
                quiz.setCreatedBy(admin);
                quiz = quizRepository.save(quiz);

                int orderIndex = 0;
                for (SeedQuizQuestion entry : sq.questions()) {
                    QuizQuestion question = new QuizQuestion();
                    question.setQuiz(quiz);
                    question.setQuestionText(entry.questionText());
                    question.setOptionsJson(mapper.writeValueAsString(entry.options()));
                    question.setCorrectOptionIndex(entry.correctOptionIndex());
                    question.setExplanation(entry.explanation());
                    question.setOrderIndex(orderIndex++);
                    quizQuestionRepository.save(question);
                }
                totalQuestionsSeeded += sq.questions().size();
            }

            log.info("Seeded {} quizzes with {} questions from quiz_questions.json", seedQuizzes.size(), totalQuestionsSeeded);
        } catch (Exception e) {
            log.error("Failed to seed quizzes from quiz_questions.json", e);
        }
    }

    /** Shape of each quiz entry in classpath:seed/quiz_questions.json. */
    private record SeedQuiz(
            String title,
            String description,
            Integer durationMinutes,
            Double passingScore,
            List<SeedQuizQuestion> questions) {
    }

    /** Shape of each question entry in classpath:seed/quiz_questions.json. */
    private record SeedQuizQuestion(
            String questionText,
            List<String> options,
            Integer correctOptionIndex,
            String explanation) {
    }

    /**
     * Reads the ~20 original Easy/Medium coding problems from
     * classpath:seed/coding_problems.json and persists them, converting each
     * entry's testCases array into the stored testCasesJson string via
     * {@link TestCaseJson#toJson(List)}.
     */
    private void seedCodingProblems(User admin) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ClassPathResource resource = new ClassPathResource("seed/coding_problems.json");
            List<SeedProblem> seedProblems = mapper.readValue(
                    resource.getInputStream(),
                    mapper.getTypeFactory().constructCollectionType(List.class, SeedProblem.class));

            for (SeedProblem sp : seedProblems) {
                CodingProblem problem = new CodingProblem();
                problem.setTitle(sp.title());
                problem.setDescription(sp.description());
                problem.setDifficulty(sp.difficulty());
                problem.setTopic(sp.topic());
                problem.setInputFormat(sp.inputFormat());
                problem.setOutputFormat(sp.outputFormat());
                problem.setConstraints(sp.constraints());
                problem.setTimeLimit(sp.timeLimit());
                problem.setMemoryLimit(sp.memoryLimit());
                problem.setTestCasesJson(TestCaseJson.toJson(sp.testCases()));
                problem.setCreatedBy(admin);
                problemRepository.save(problem);
            }

            log.info("Seeded {} coding problems from coding_problems.json", seedProblems.size());
        } catch (Exception e) {
            log.error("Failed to seed coding problems from coding_problems.json", e);
        }
    }

    /** Shape of each entry in classpath:seed/coding_problems.json. */
    private record SeedProblem(
            String title,
            String description,
            String difficulty,
            String topic,
            String inputFormat,
            String outputFormat,
            String constraints,
            Integer timeLimit,
            Integer memoryLimit,
            List<TestCase> testCases) {
    }

    /**
     * Reads the ~25 HR interview questions from classpath:seed/hr_questions.json
     * and persists each one as an HRQuestion, covering all 9 categories the
     * frontend filters by.
     */
    private void seedHrQuestions(User admin) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ClassPathResource resource = new ClassPathResource("seed/hr_questions.json");
            List<SeedHrQuestion> seedHrQuestions = mapper.readValue(
                    resource.getInputStream(),
                    mapper.getTypeFactory().constructCollectionType(List.class, SeedHrQuestion.class));

            for (SeedHrQuestion sq : seedHrQuestions) {
                HRQuestion hrQuestion = new HRQuestion();
                hrQuestion.setQuestion(sq.question());
                hrQuestion.setCategory(sq.category());
                hrQuestion.setGuidance(sq.guidance());
                hrQuestion.setAnswerPointers(sq.answerPointers());
                hrQuestion.setCreatedBy(admin);
                hrQuestionRepository.save(hrQuestion);
            }

            log.info("Seeded {} HR questions from hr_questions.json", seedHrQuestions.size());
        } catch (Exception e) {
            log.error("Failed to seed HR questions from hr_questions.json", e);
        }
    }

    /** Shape of each entry in classpath:seed/hr_questions.json. */
    private record SeedHrQuestion(
            String question,
            String category,
            String guidance,
            String answerPointers) {
    }

    private User user(String username, String email, String role, String hash, boolean profileCompleted) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword(hash);
        u.setRole(role);
        u.setActive(true);
        u.setProfileCompleted(profileCompleted);
        return userRepository.save(u);
    }
}

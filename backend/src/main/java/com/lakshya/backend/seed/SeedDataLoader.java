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

        Quiz quiz = new Quiz();
        quiz.setTitle("Java Fundamentals");
        quiz.setDescription("OOP, collections and exceptions basics.");
        quiz.setDurationMinutes(20);
        quiz.setTotalQuestions(10);
        quiz.setPassingScore(60.0);
        quiz.setCreatedBy(admin);
        quizRepository.save(quiz);

        log.info("Seeded demo data. Logins: admin / mentor1 / student1 (password: {})", DEMO_PASSWORD);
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

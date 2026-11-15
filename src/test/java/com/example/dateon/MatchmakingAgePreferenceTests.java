package com.example.dateon;

import com.example.dateon.Models.Users;
import com.example.dateon.Repo.UserRepo;
import com.example.dateon.Service.UserServices;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class MatchmakingAgePreferenceTests {

    @Autowired
    private UserRepo userRepo;

    @Autowired
    private UserServices userServices;

    @BeforeEach
    void setUp() {
        userRepo.deleteAll();
    }

    private Users createTestUser(String name, String mail, String gender, int age, String location, Integer prefMin, Integer prefMax) {
        Users u = new Users();
        u.setName(name);
        u.setMail(mail);
        u.setPassword("password123");
        u.setGender(gender);
        u.setAge(age);
        u.setDob("2000-01-01");
        u.setLocation(location);
        u.setPreferredMinAge(prefMin);
        u.setPreferredMaxAge(prefMax);
        u.setStatus("WAITING_FOR_MATCH");
        u.setLock(false);
        u.setPaused(false);
        return userRepo.save(u);
    }

    @Test
    @DisplayName("Verify User Creation & Profile Update with Age Preferences")
    void testUserAgePreferencePersistence() {
        Users newUser = new Users();
        newUser.setName("Alex");
        newUser.setMail("alex_test@example.com");
        newUser.setPassword("Pass1234");
        newUser.setGender("Male");
        newUser.setAge(25);
        newUser.setLocation("New York");
        newUser.setPreferredMinAge(22);
        newUser.setPreferredMaxAge(28);

        Users created = userServices.createNewUser(newUser);
        assertNotNull(created);
        assertEquals(22, created.getPreferredMinAge());
        assertEquals(28, created.getPreferredMaxAge());

        // Update age preferences to different values
        Users updateDto = new Users();
        updateDto.setPreferredMinAge(24);
        updateDto.setPreferredMaxAge(30);

        Users updated = userServices.updateUser(created.getId(), updateDto);
        assertEquals(24, updated.getPreferredMinAge());
        assertEquals(30, updated.getPreferredMaxAge());

        // Clear age preference (skip preference / match any age)
        Users clearDto = new Users();
        clearDto.setPreferredMinAge(0);
        clearDto.setPreferredMaxAge(0);

        Users cleared = userServices.updateUser(created.getId(), clearDto);
        assertNull(cleared.getPreferredMinAge());
        assertNull(cleared.getPreferredMaxAge());
    }

    @Test
    @DisplayName("Verify Optimal Candidate Search Honors Age Preference Strict Range")
    void testOptimalCandidateSearchWithAgePreference() {
        // Target User: Male, age 26, looking for Female aged 23 to 27
        Users target = createTestUser("John", "john@example.com", "Male", 26, "Bengaluru", 23, 27);

        // Candidate 1: Female, 24, Bengaluru (Within range) -> Should be included
        Users inRange1 = createTestUser("Sara", "sara@example.com", "Female", 24, "Bengaluru", null, null);

        // Candidate 2: Female, 26, Bengaluru (Within range) -> Should be included
        Users inRange2 = createTestUser("Maya", "maya@example.com", "Female", 26, "Bengaluru", null, null);

        // Candidate 3: Female, 32, Bengaluru (Outside range: too old) -> Must be excluded
        createTestUser("Elena", "elena@example.com", "Female", 32, "Bengaluru", null, null);

        // Candidate 4: Female, 20, Bengaluru (Outside range: too young) -> Must be excluded
        createTestUser("Tina", "tina@example.com", "Female", 20, "Bengaluru", null, null);

        List<Users> candidates = userRepo.findOptimalCandidates(
                target.getGender(),
                target.getLocation(),
                target.getAge(),
                target.getPreferredMinAge(),
                target.getPreferredMaxAge(),
                Collections.singletonList(target.getId()),
                PageRequest.of(0, 25)
        );

        assertEquals(2, candidates.size());
        List<String> names = candidates.stream().map(Users::getName).toList();
        assertTrue(names.contains("Sara"));
        assertTrue(names.contains("Maya"));
        assertFalse(names.contains("Elena"));
        assertFalse(names.contains("Tina"));
    }

    @Test
    @DisplayName("Verify Normal Fallback Flow When Age Preference Is Skipped (Null)")
    void testCandidateSearchWithoutAgePreference() {
        // Target User: Male, age 26, skipped age preference (null)
        Users target = createTestUser("JohnNoPref", "john_nopref@example.com", "Male", 26, "Bengaluru", null, null);

        // Candidates of various ages
        createTestUser("Sara2", "sara2@example.com", "Female", 24, "Bengaluru", null, null);
        createTestUser("Elena2", "elena2@example.com", "Female", 32, "Bengaluru", null, null);
        createTestUser("Tina2", "tina2@example.com", "Female", 20, "Bengaluru", null, null);

        List<Users> candidates = userRepo.findOptimalCandidates(
                target.getGender(),
                target.getLocation(),
                target.getAge(),
                null,
                null,
                Collections.singletonList(target.getId()),
                PageRequest.of(0, 25)
        );

        // All 3 candidates are returned and ordered by age proximity to 26
        // Proximities: Sara(24): delta 2, Tina(20): delta 6, Elena(32): delta 6
        assertEquals(3, candidates.size());
        assertEquals("Sara2", candidates.get(0).getName());
    }

    @Autowired
    private com.example.dateon.Service.Matcher matcher;

    @Test
    @DisplayName("Verify Mutual Age Constraint: Candidate's Own Age Preference Is Respected")
    void testMutualAgePreferenceConstraint() {
        // Target User: Male, age 21, no age preference
        Users youngTarget = createTestUser("YoungMan", "young@example.com", "Male", 21, "Bengaluru", null, null);

        // Candidate: Female, age 26, strictly looking for partners 25 to 30
        createTestUser("SelectiveLady", "selective@example.com", "Female", 26, "Bengaluru", 25, 30);

        List<Users> candidates = userRepo.findOptimalCandidates(
                youngTarget.getGender(),
                youngTarget.getLocation(),
                youngTarget.getAge(),
                null,
                null,
                Collections.singletonList(youngTarget.getId()),
                PageRequest.of(0, 25)
        );

        // SelectiveLady requires partner >= 25. Since YoungMan is 21, she must NOT be returned
        assertFalse(candidates.stream().anyMatch(u -> u.getName().equals("SelectiveLady")));
    }

    @Test
    @DisplayName("Verify Matcher Process Match Pairs Strictly Within Preferred Age Range")
    void testMatcherWithAgePreference() {
        // User A: Male, 25, looking for 22 to 26
        Users userA = createTestUser("UserA", "usera@example.com", "Male", 25, "Bengaluru", 22, 26);
        userA.setCompatibilityScore(0.90);
        userRepo.save(userA);

        // Candidate Out of Range: Female, 35, high compatibility 0.95
        Users candidateOutOfRange = createTestUser("OlderLady", "older@example.com", "Female", 35, "Bengaluru", null, null);
        candidateOutOfRange.setCompatibilityScore(0.95);
        userRepo.save(candidateOutOfRange);

        // Candidate In Range: Female, 24, compatibility 0.85
        Users candidateInRange = createTestUser("MatchingLady", "matching@example.com", "Female", 24, "Bengaluru", null, null);
        candidateInRange.setCompatibilityScore(0.85);
        userRepo.save(candidateInRange);

        // Run matcher for userA
        matcher.processMatch(userA.getId());

        Users refreshedA = userRepo.findById(userA.getId()).orElseThrow();
        assertEquals("MATCHED", refreshedA.getStatus());
        assertEquals(candidateInRange.getId(), refreshedA.getLoid());

        Users refreshedInRange = userRepo.findById(candidateInRange.getId()).orElseThrow();
        assertEquals("MATCHED", refreshedInRange.getStatus());
        assertEquals(userA.getId(), refreshedInRange.getLoid());

        Users refreshedOutOfRange = userRepo.findById(candidateOutOfRange.getId()).orElseThrow();
        assertNotEquals("MATCHED", refreshedOutOfRange.getStatus());
    }
}

# Unmatch Action, Instant Data Purge & 5-Day Cooldown Flow

This sequence diagram illustrates what happens when a user decides to unmatch in DateOn: the **Instant Zero-Trace Data Purge** of all chat messages and logs, the separation of the partner back into the matchmaking pool, and the initiation and completion of the **5-Day Reflection Cooldown**.

```mermaid
sequenceDiagram
    autonumber
    actor UserA as User A (Initiator)
    participant AppA as User A Mobile App
    participant Backend as Spring Boot (UserController)
    participant Service as UserServices.java
    participant ChatRepo as ChatMessageRepository
    participant UserRepo as UserRepo (PostgreSQL)
    participant STOMP as WebSocket Broker
    participant AppB as User B Mobile App
    actor UserB as User B (Partner)

    %% Step 1: Confirmation
    Note over UserA,AppA: Step 1: Unmatch Confirmation Dialog
    UserA->>AppA: Clicks "Pass / Unmatch"
    AppA->>UserA: Shows Dialog: "This permanently purges all chats and initiates a mandatory 5-day cooldown."
    UserA->>AppA: Confirms Unmatch

    %% Step 2: Unmatch Execution & Data Purge
    Note over AppA,UserRepo: Step 2: Irreversible Database Purge & Cooldown Setting
    AppA->>Backend: POST /user/{userA.id}/unmatch [Header: Authorization]
    Backend->>Service: unmatchUser(userA.id)
    Service->>UserRepo: findById(userA.id) -> currentUser
    Service->>UserRepo: findById(currentUser.loid) -> matchedUser (User B)

    %% Permanent Message Destruction
    Service->>ChatRepo: deleteConversation(UserA.id, UserB.id)
    ChatRepo-->>Service: All chat messages permanently erased from PostgreSQL!

    %% Reset Partner B (Free to be matched again)
    Service->>UserRepo: User B: setLoid(0), setStatus("REGISTERED"), setAnswerToMatchQuestion(""), setMatchTime(null)
    UserRepo-->>Service: User B reset committed

    %% Place Initiator A on 5-Day Cooldown
    Service->>UserRepo: User A: setLoid(0), setStatus("COOLDOWN"), setMatchCooldownUntil(now + 5 days), setAnswerToMatchQuestion("")
    UserRepo-->>Service: User A cooldown committed

    %% Step 3: Real-Time Event Broadcast
    Note over Service,AppB: Step 3: Instant WebSocket Push to Both Devices
    Service->>STOMP: convertAndSend("/topic/user.status." + userA.id, "COOLDOWN")
    Service->>STOMP: convertAndSend("/topic/user.status." + userB.id, "UNMATCHED")
    Service-->>Backend: Users entity
    Backend-->>AppA: 200 OK (Unmatch succeeded)

    %% Step 4: UI State Shifts
    Note over AppA,AppB: Step 4: Client State Transitions
    STOMP-->>AppB: Receives update -> Clears match view, returns to REGISTERED waiting state
    AppB->>UserB: Toast: "Your match has ended. Your profile is active for new pairing."

    STOMP-->>AppA: Receives COOLDOWN payload
    AppA->>UserA: Renders 5-Day Reflection Cooldown Screen (Live countdown timer: "4d 23h 59m")

    %% Step 5: Mid-Cooldown Quiz Refinement
    Note over UserA,AppA: Step 5: Mid-Cooldown Profile Optimization
    UserA->>AppA: Clicks "Update Profile / Refine Quiz"
    AppA->>UserA: Opens EditQuizScreen (Allows updating responses during pause)

    %% Step 6: Cooldown Expiration & Profile Unlocking
    Note over UserA,UserRepo: Step 6: 5-Day Timer Completes & Profile Unlock
    Note over AppA: Timer reaches 0 -> now.isAfter(matchCooldownUntil) == true
    AppA->>UserA: Cooldown Finished! "Unlock Profile to start matching again"
    UserA->>AppA: Clicks "Unlock Profile"
    AppA->>Backend: POST /user/{userA.id}/unlock-cooldown [Header: Authorization]
    Backend->>Service: unlockCooldown(userA.id)
    Service->>UserRepo: User A: setMatchCooldownUntil(null), setStatus("REGISTERED")
    UserRepo-->>Service: User A unlocked
    Service-->>Backend: void
    Backend-->>AppA: 200 OK
    AppA->>UserA: Profile re-enrolled in AI matchmaking pool!
```

# Dual Icebreaker & Chat Unlock Flow

This sequence diagram depicts DateOn's signature **Dual Icebreaker Gate** mechanism. Direct messaging remains strictly locked until both partners submit thoughtful answers to each other's custom Icebreaker questions, ensuring mutual investment and eliminating low-effort openers.

```mermaid
sequenceDiagram
    autonumber
    actor UserA as User A (Initiator)
    actor UserB as User B (Match)
    participant AppA as User A Mobile App
    participant AppB as User B Mobile App
    participant Backend as Spring Boot (UserController)
    participant Service as UserServices.java
    participant DB as PostgreSQL (Users)
    participant STOMP as WebSocket (/topic/user.status.{id})

    Note over UserA,UserB: State: Users are MATCHED, but Chat is LOCKED (bothAnswered == false)
    AppA->>AppA: Evaluates bothAnswered: (userA.answer.isNotEmpty && userB.answer.isNotEmpty) -> FALSE
    AppA->>UserA: Displays Blurred Portrait + "Icebreaker Gate: Answer to Unlock Chat"
    AppB->>AppB: Evaluates bothAnswered -> FALSE
    AppB->>UserB: Displays Blurred Portrait + "Icebreaker Gate: Answer to Unlock Chat"

    %% User A Answers
    Note over UserA,DB: Step 1: User A Answers User B's Custom Icebreaker
    UserA->>AppA: Reads User B's Question & Types Answer ("Dead Poets Society...")
    AppA->>Backend: POST /user/{userA.id}/answer-match-question {"answer": "..."} [Header: Authorization]
    Backend->>Service: answerMatchQuestion(userA.id, answer)
    Service->>DB: userA.setAnswerToMatchQuestion(answer); repo.save(userA)
    DB-->>Service: User A updated
    Service-->>Backend: 200 OK
    Backend-->>AppA: 200 OK

    %% Broadcast User A update
    Backend->>STOMP: convertAndSend("/topic/user.status." + userA.id, "UPDATED")
    Backend->>STOMP: convertAndSend("/topic/user.status." + userB.id, "UPDATED")
    STOMP-->>AppA: Reloads user status -> (User A answered, but User B still pending -> Chat still locked)
    STOMP-->>AppB: Reloads user status -> App B sees User A has answered!

    %% User B Answers
    Note over UserB,DB: Step 2: User B Answers User A's Custom Icebreaker
    UserB->>AppB: Reads User A's Question & Types Answer ("Radical honesty...")
    AppB->>Backend: POST /user/{userB.id}/answer-match-question {"answer": "..."} [Header: Authorization]
    Backend->>Service: answerMatchQuestion(userB.id, answer)
    Service->>DB: userB.setAnswerToMatchQuestion(answer); repo.save(userB)
    DB-->>Service: User B updated
    Service-->>Backend: 200 OK
    Backend-->>AppB: 200 OK

    %% Broadcast User B update -> Mutual Gate Cleared!
    Note over Backend,UserB: Step 3: Mutual Condition Satisfied -> Chat Unlocks on Both Clients
    Backend->>STOMP: convertAndSend("/topic/user.status." + userA.id, "UNLOCKED")
    Backend->>STOMP: convertAndSend("/topic/user.status." + userB.id, "UNLOCKED")
    
    STOMP-->>AppA: Reloads user status -> bothAnswered == TRUE!
    STOMP-->>AppB: Reloads user status -> bothAnswered == TRUE!

    AppA->>UserA: Chat tab UNLOCKED! Displays "Start Conversation" button & Pinned Icebreaker Banner
    AppB->>UserB: Chat tab UNLOCKED! Displays "Start Conversation" button & Pinned Icebreaker Banner
```

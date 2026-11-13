# AI Compatibility Matchmaking Flow

This sequence diagram depicts how DateOn's automated matchmaking engine operates, connecting the Spring Boot backend with the Python FastAPI microservice running the multi-output TensorFlow Keras neural network model.

```mermaid
sequenceDiagram
    autonumber
    participant Scheduler as Backend Matchmaker / Trigger
    participant Backend as Spring Boot (UserServices.java)
    participant AIService as AIService.java (Spring Boot)
    participant FastApi as Python AI Microservice (FastAPI on Port 8000)
    participant Keras as TensorFlow Keras Model (compatibility_model.keras)
    participant DB as PostgreSQL (Users, Questions)
    participant STOMP as WebSocket Broker (SimpMessagingTemplate)
    participant FCM as Firebase Cloud Messaging
    participant UserA_App as User A Mobile App
    participant UserB_App as User B Mobile App

    Note over Scheduler,DB: Step 1: Candidate Pool Extraction
    Scheduler->>Backend: Trigger Matchmaking Cycle
    Backend->>DB: Fetch un-matched, eligible users (status='REGISTERED', isPaused=false, loid=0, cooldownExpired=true)
    DB-->>Backend: Target User A and eligible Candidates List [User B, User C, ...]

    Note over Backend,FastApi: Step 2: Psychological Vector Mapping & Microservice Call
    Backend->>AIService: getCompatibilityScore(User A, Candidates)
    AIService->>AIService: mapUserToQuizAnswers(User A) -> 15 psychological dimension vectors
    AIService->>AIService: mapCandidatesToQuizAnswers(Candidates)
    
    AIService->>FastApi: POST /predict_compatibility [Header: X-Internal-Token: {AI_SECRET_KEY}]
    Note over FastApi: FastAPI validates API token (verify_api_key)
    
    Note over FastApi,Keras: Step 3: Multi-Output Neural Network Prediction
    FastApi->>Keras: model.predict(encoded_feature_tensors)
    Keras-->>FastApi: Multi-output predictions: [overall_score, values_score, lifestyle_score, communication_score]
    FastApi-->>AIService: 200 OK MatchResponseDTO {"results": [{"candidate_id": B, "compatibility_score": 0.96}, ...]}
    
    AIService-->>Backend: Returns Best Candidate (User B) with 96% Compatibility

    Note over Backend,DB: Step 4: Mutual Linkage & Database Commitment
    Backend->>AIService: getDetailedBreakdown(User A, User B)
    AIService->>FastApi: POST /predict_detailed_breakdown
    FastApi-->>AIService: DetailedBreakdownDTO (Pillar scores & psychological subtitles)
    AIService-->>Backend: Compatibility Breakdown (Values: 94%, Lifestyle: 88%, Comm: 92%)

    Backend->>DB: User A: setLoid(User B.id), setStatus("MATCHED"), setMatchTime(now), setCompatibilityScore(0.96)
    Backend->>DB: User B: setLoid(User A.id), setStatus("MATCHED"), setMatchTime(now), setCompatibilityScore(0.96)
    DB-->>Backend: Transactions Committed

    Note over Backend,UserB_App: Step 5: Real-Time Event Broadcast & Push Notification
    Backend->>STOMP: convertAndSend("/topic/user.status." + UserA.id, "MATCHED")
    Backend->>STOMP: convertAndSend("/topic/user.status." + UserB.id, "MATCHED")
    STOMP-->>UserA_App: Status update payload received -> triggers _loadUserStatus()
    STOMP-->>UserB_App: Status update payload received -> triggers _loadUserStatus()

    Backend->>FCM: Send FCM Push Notification to User A & B tokens ("New Match Found ✨")
    FCM-->>UserA_App: Native System Push Notification
    FCM-->>UserB_App: Native System Push Notification

    Note over UserA_App,UserB_App: Both apps display Matched State with Blurred Portrait (Day 1) and locked chat
```

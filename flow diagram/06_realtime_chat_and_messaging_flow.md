# Real-Time Chat & Messaging Flow

This sequence diagram depicts the real-time communication pipeline in DateOn, utilizing STOMP over WebSocket (`/ws`), PostgreSQL message persistence, Firebase Cloud Messaging (`FCM`) for background push notifications, and dynamic icebreaker suggestion chips.

```mermaid
sequenceDiagram
    autonumber
    actor UserA as User A (Sender)
    participant AppA as User A App (ChatScreen)
    participant WS as WebSocket Broker (STOMP /ws)
    participant Controller as Spring Boot (ChatController.java)
    participant Service as ChatService.java
    participant DB as PostgreSQL (ChatMessage Table)
    participant FCM as Firebase Cloud Messaging
    participant AppB as User B App (Recipient)
    actor UserB as User B (Recipient)

    %% Step 1: Connection & Subscription
    Note over UserA,AppB: Step 1: WebSocket Handshake & Session Initialization
    AppA->>WS: Connects to ws://.../ws [Headers: Authorization: Bearer <jwt>]
    AppB->>WS: Connects to ws://.../ws [Headers: Authorization: Bearer <jwt>]
    WS-->>AppA: Connected (STOMP CONNECTED Frame)
    WS-->>AppB: Connected (STOMP CONNECTED Frame)
    
    AppA->>WS: SUBSCRIBE /user/queue/messages
    AppB->>WS: SUBSCRIBE /user/queue/messages

    %% Step 2: Load History & Icebreakers
    Note over AppA,DB: Step 2: Historical Chat & Suggestion Fetching
    AppA->>Controller: GET /messages/{userA.id}/{userB.id} [Header: Authorization]
    Controller->>Service: getConversation(userA.id, userB.id)
    Service->>DB: chatMessageRepository.findConversation(userA.id, userB.id)
    DB-->>Service: Ordered message history
    Service-->>Controller: List<ChatMessage>
    Controller-->>AppA: 200 OK [Messages Array]
    
    AppA->>Controller: GET /api/icebreakers/random?limit=3
    Controller-->>AppA: 200 OK ["What is your favorite travel memory?", ...]
    AppA->>UserA: Renders Chat History, Pinned Icebreaker Banner, & Suggestion Chips

    %% Step 3: Sending a Message
    Note over UserA,DB: Step 3: Message Dispatch & Dual Icebreaker Gate Validation
    UserA->>AppA: Types message / clicks Icebreaker chip & presses Send
    AppA->>WS: SEND /app/chat {"senderId": A, "recipientId": B, "content": "..."}
    WS->>Controller: processMessage(@Payload ChatMessage)
    Controller->>Service: processAndSendMessage(ChatMessage)
    
    Service->>DB: Validates both users have non-empty answerToMatchQuestion
    alt Either User Answer Missing
        Service-->>Controller: Throws RuntimeException ("Both users must answer...")
        Note over Service: Message Rejected (Chat Gate Enforced)
    else Mutual Answers Verified
        Service->>Service: chatMessage.setTimestamp(LocalDateTime.now())
        Service->>DB: chatMessageRepository.save(chatMessage)
        DB-->>Service: Persisted ChatMessage with Generated ID

        %% Step 4: Real-time Dispatch & Echo
        Note over Service,AppB: Step 4: Live Delivery & Sender Echo
        Service->>WS: convertAndSendToUser(UserB.email, "/queue/messages", savedMessage)
        WS-->>AppB: MESSAGE /user/queue/messages {savedMessage}
        AppB->>UserB: Appends message to chat bubble in real-time

        Service->>WS: convertAndSendToUser(UserA.email, "/queue/messages", savedMessage)
        WS-->>AppA: MESSAGE /user/queue/messages {savedMessage} (Echo Confirmation)
        AppA->>AppA: Updates UI bubble state from pending to sent

        %% Step 5: Background Push Notification
        Note over Service,AppB: Step 5: Firebase Cloud Messaging Push (If App Backgrounded)
        Service->>FCM: Send push notification to User B's device token
        FCM-->>AppB: Push payload {"title": "New Message ✨", "body": "...", "senderId": A}
        AppB-->>UserB: System notification appears on lock screen
    end
```

# DateOn System Flow Diagrams

This directory contains the complete collection of end-to-end sequence flow diagrams illustrating the operational architecture, user journeys, and backend mechanics of the **DateOn** application.

---

## 🗺️ High-Level System Architecture

```mermaid
flowchart TD
    Client["📱 DateOn Mobile App (Flutter)<br/>• Android FLAG_SECURE<br/>• FlutterSecureStorage<br/>• Stomp Dart Client"]
    
    subgraph SpringBoot["☕ Spring Boot Backend (Port 8080)"]
        Security["Spring Security + JWT"]
        UserController["UserController"]
        ChatController["ChatController"]
        UserServices["UserServices"]
        ChatService["ChatService"]
        AIService["AIService (HTTP Client)"]
        WSBroker["SimpMessagingTemplate (STOMP /ws)"]
    end
    
    subgraph AI["🧠 Python AI Microservice (Port 8000)"]
        FastAPI["FastAPI App (main.py)"]
        TensorFlow["TensorFlow Keras Neural Network<br/>• Multi-Output Prediction<br/>• Overall, Values, Lifestyle, Comm."]
    end

    subgraph External["☁️ External Services"]
        Postgres[("🐘 PostgreSQL Database<br/>Users, Questions, ChatMessages, UserForgotPass")]
        Firebase["🔥 Firebase<br/>• SMS Phone Auth OTP<br/>• Firebase Cloud Messaging (FCM)"]
    end

    Client -->|REST API over HTTPS| Security
    Security --> UserController
    Client -->|WebSocket STOMP over WSS| WSBroker
    WSBroker --> ChatController
    ChatController --> ChatService
    UserController --> UserServices

    UserServices --> Postgres
    ChatService --> Postgres
    UserServices --> AIService
    AIService -->|Internal API Token| FastAPI
    FastAPI --> TensorFlow
    
    Client -->|SMS Verification| Firebase
    ChatService -->|Push Notifications| Firebase
    Firebase -->|FCM Push| Client
```

---

## 📑 Index of Sequence Flow Diagrams

| # | Flow Diagram | Description |
| :---: | :--- | :--- |
| **01** | [**User Registration & Onboarding Flow**](./01_user_registration_and_onboarding_flow.md) | Pre-validation of duplicate credentials, Firebase Phone SMS OTP verification, profile creation, 10-question compatibility quiz, custom Icebreaker definition, and profile completion. |
| **02** | [**Authentication & Session Management Flow**](./02_authentication_and_session_management_flow.md) | Email/password verification, BCrypt password checking, signed JWT issuance, encrypted storage via `FlutterSecureStorage`, session expiry validation on app launch, and FCM token synchronization. |
| **03** | [**Forgot & Change Password Flow**](./03_forgot_and_change_password_flow.md) | Password recovery, 8-character temporary password generation via UUID, database audit record in `UserForgotPass`, account password update with BCrypt, and profile-authenticated password change. |
| **04** | [**AI Compatibility Matchmaking Flow**](./04_ai_compatibility_matchmaking_flow.md) | Candidate pool filtering, psychological vector transformation, Spring Boot to FastAPI integration (`/predict_compatibility`), multi-output TensorFlow model execution, candidate linkage (`loid`), and real-time status push. |
| **05** | [**Dual Icebreaker & Chat Unlock Flow**](./05_dual_icebreaker_and_chat_unlock_flow.md) | Mutual question-gating mechanics: chat remains locked until both users answer each other's custom Icebreaker questions, followed by automatic unlocking and pinned banner display. |
| **06** | [**Real-Time Chat & Messaging Flow**](./06_realtime_chat_and_messaging_flow.md) | STOMP over WebSocket connection, message persistence in PostgreSQL (`ChatMessage`), real-time delivery to recipient queue, FCM background push notifications, and random icebreaker suggestions. |
| **07** | [**5-Day Progressive Blind Date & Photo Reveal Flow**](./07_5day_progressive_blind_reveal_flow.md) | Mathematical day calculation from `matchTime`, progressive image blur softening from Day 1 (Sigma 5.0) to Day 5 (Sigma 0.0), and Android hardware `FLAG_SECURE` screenshot prevention. |
| **08** | [**Unmatch Action, Instant Data Purge & 5-Day Cooldown Flow**](./08_unmatch_purge_and_5day_cooldown_flow.md) | Irreversible database wipe of all chat messages and logs upon unmatch, releasing the partner back to the pool, enforcing the 5-day reflection cooldown with mid-cooldown quiz review, and profile unlock. |
| **09** | [**Profile Management, Account Pause & Deletion Flow**](./09_profile_management_pause_and_deletion_flow.md) | Updating bio and preferences, profile picture upload, toggling account pause (with automatic partner release), and permanent GDPR-compliant account deletion. |

---

## 🎯 Key Architectural Principles of DateOn

1. **Anti-Swipe Philosophy (One Match at a Time):** Unlike traditional apps with infinite swipe decks, DateOn pairs users with a single, highly compatible match at a time, eliminating choice overload and dating fatigue.
2. **Dual Icebreaker Lock:** Eliminates low-effort "hey" openers. Both users must answer each other's custom question before messaging can begin.
3. **5-Day Progressive Reveal:** Paces the connection so emotional and intellectual chemistry precede visual evaluation.
4. **Instant Zero-Trace Purge:** Complete and permanent deletion of conversations from the database upon unmatching.
5. **Mandatory 5-Day Cooldown:** Encourages deliberate, intentional relationship building by pausing matchmaking for 5 days after an unmatch.
6. **Hardware-Level Privacy:** Prevents screenshots of sensitive profile data and unrevealed photos using native `FLAG_SECURE`.

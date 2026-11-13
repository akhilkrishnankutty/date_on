# 5-Day Progressive Blind Date & Photo Reveal Flow

This sequence diagram depicts DateOn's signature visual pacing mechanic: the **5-Day Progressive Unblurring Engine**, combined with native Android hardware-level `FLAG_SECURE` screenshot prevention.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant App as DateOn Mobile App (Flutter)
    participant OS as Android OS (Window Manager)
    participant Backend as Spring Boot (UserController)
    participant DB as PostgreSQL (Users Table)

    %% Step 1: Security Shield Initialization
    Note over App,OS: Step 1: Native Screenshot & Screen Recording Prevention
    App->>OS: MainActivity.kt: Evaluates ApplicationInfo.FLAG_DEBUGGABLE
    alt Release Production Build
        App->>OS: window.setFlags(FLAG_SECURE, FLAG_SECURE)
        OS-->>App: Hardware Screenshot Shield Active
        Note over OS: System blocks screenshots, screen recording, & task switcher previews
    else Debug Build
        Note over OS: Screenshots permitted for development/testing
    end

    %% Step 2: Progressive Reveal Calculation
    Note over User,DB: Step 2: Day-by-Day Unblur Mathematical Resolution
    App->>Backend: GET /user/{matchId}?requestorId={currentUserId}
    Backend->>DB: repo.findById(matchId)
    DB-->>Backend: Matched Users entity (contains matchTime: "2026-11-09T10:00:00")
    Backend-->>App: UserDto with matchTime & profilePictureUrl

    App->>App: Parse matchDate = DateTime.parse(matchTime)
    App->>App: Calculate: daysElapsed = now.difference(matchDate).inDays + 1
    App->>App: day = daysElapsed.clamp(1, 5)

    %% Step 3: Progressive Sigma Blur Calibration
    Note over App: Step 3: Calibrated ImageFilter.blur(sigmaX, sigmaY)
    alt Day 1 (Days Elapsed == 1)
        App->>App: blurSigma = 5.0 (Soft mysterious bokeh silhouette)
        App->>User: Displays Day 1 indicator + Locked chat prompt
    else Day 2 (Days Elapsed == 2)
        App->>App: blurSigma = 3.5 (Soft facial contours begin to emerge)
        App->>User: Displays Day 2 indicator + Active conversation mode
    else Day 3 (Days Elapsed == 3)
        App->>App: blurSigma = 2.2 (Facial outlines become discernible)
        App->>User: Displays Day 3 indicator + Emotional chemistry deepening
    else Day 4 (Days Elapsed == 4)
        App->>App: blurSigma = 1.0 (Near clarity, high anticipation)
        App->>User: Displays Day 4 indicator + Approaching reveal
    else Day 5+ (Days Elapsed >= 5)
        App->>App: blurSigma = 0.0 (isFullyRevealed = true)
        App->>User: 100% Full Crystal Clear Reveal! Celebratory badge & In-person date planning
    end

    %% Step 4: Screenshot Attempt Trapping
    Note over User,OS: Step 4: Screenshot Attempt Handling
    User->>OS: Attempts hardware screenshot (Power + Vol Down)
    OS-->>User: "Can't take screenshot due to security policy" (FLAG_SECURE enforced)
```

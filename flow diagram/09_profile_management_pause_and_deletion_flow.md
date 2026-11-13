# Profile Management, Account Pause & Deletion Flow

This sequence diagram illustrates the lifecycle of managing profile information, uploading cropped profile pictures, toggling the account pause state (with automatic partner release), and executing permanent, irreversible account deletion in DateOn.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant App as DateOn Mobile App (Flutter)
    participant Backend as Spring Boot (UserController)
    participant Service as UserServices.java
    participant ChatRepo as ChatMessageRepository
    participant ForgotRepo as UserForgotPassRepo
    participant UserRepo as UserRepo (PostgreSQL)
    participant Storage as FlutterSecureStorage

    %% Flow A: Profile Update & Image Upload
    Note over User,UserRepo: Flow A: Profile Modification & Photo Upload
    User->>App: Edits Bio, Workplace, Location or Interests
    App->>Backend: PUT /user/{userId}/update (UserDto) [Header: Authorization]
    Backend->>Service: updateUser(UserDto)
    Service->>UserRepo: repo.save(updatedUser)
    UserRepo-->>Service: User saved
    Service-->>Backend: 200 OK
    Backend-->>App: 200 OK

    User->>App: Picks new photo via image_picker
    App->>Backend: POST /user/{userId}/profile-picture [Multipart Form: 'file']
    Backend->>Service: uploadProfilePicture(userId, file)
    Service->>UserRepo: user.setProfilePictureUrl(pathOrBytes); repo.save(user)
    UserRepo-->>Service: Saved
    Service-->>Backend: 200 OK
    Backend-->>App: 200 OK (Avatar refreshed on profile)

    %% Flow B: Toggle Account Pause
    Note over User,UserRepo: Flow B: Toggle Account Pause (Step Away from Dating)
    User->>App: Toggles "Pause Account" in Settings
    App->>Backend: POST /user/{userId}/pause [Header: Authorization]
    Backend->>Service: toggleAccountPause(userId)
    
    alt User is Currently Active -> Pausing Account
        alt User Currently Matched (loid != 0)
            Note over Service: Force unmatch partner so they are released immediately!
            Service->>Service: unmatchUser(userId)
        end
        Service->>UserRepo: user.setPaused(true); user.setStatus("PAUSED"); repo.save(user)
        UserRepo-->>Service: Saved
        Service-->>Backend: Returns isPaused = true
        Backend-->>App: 200 OK {"isPaused": true}
        App->>User: Profile Paused (Excluded from AI Matchmaking Pool)
    else User is Currently Paused -> Resuming Account
        Service->>Service: user.setPaused(false)
        alt Has Active Unexpired Cooldown
            Service->>UserRepo: user.setStatus("COOLDOWN"); repo.save(user)
            Note over Service: Returned to cooldown; not placed in matchmaking until cooldown ends
        else No Active Cooldown
            Service->>UserRepo: user.setStatus("REGISTERED"); repo.save(user)
            Note over Service: Re-enrolled in AI matchmaking pool
        end
        Service-->>Backend: Returns isPaused = false
        Backend-->>App: 200 OK {"isPaused": false}
        App->>User: Profile Resumed & Active
    end

    %% Flow C: Permanent Account Deletion
    Note over User,Storage: Flow C: Irreversible Account Deletion (GDPR / Privacy Compliance)
    User->>App: Settings > "Delete Account"
    App->>User: Confirmation Dialog: "All personal data, chat history, and quiz answers will be permanently deleted."
    User->>App: Confirms Deletion
    
    App->>Backend: DELETE /user/{userId}/delete [Header: Authorization]
    Backend->>Service: deleteUser(userId)
    
    alt User Currently Matched
        Service->>Service: unmatchUser(userId) (Frees partner safely)
    end
    
    %% Wipe all associated data
    Service->>ChatRepo: deleteAllUserMessages(userId)
    ChatRepo-->>Service: All sent and received messages wiped
    
    Service->>ForgotRepo: deleteByMail(user.getMail())
    ForgotRepo-->>Service: Audit tokens wiped
    
    Service->>UserRepo: repo.delete(user)
    UserRepo-->>Service: User record completely deleted from database
    
    Service-->>Backend: void
    Backend-->>App: 200 OK
    
    %% Local Clean-up
    App->>Storage: deleteAll() (Clears auth_token, user_id, preferences)
    App->>User: Account Deleted. Navigates back to LoginScreen.
```

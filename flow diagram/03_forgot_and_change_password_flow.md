# Forgot & Change Password Flow

This sequence diagram illustrates the lifecycle of password recovery, temporary password generation, database audit logging in `UserForgotPass`, and subsequent user password updating via the profile settings.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant App as DateOn Mobile App (Flutter)
    participant Backend as Spring Boot (UserController)
    participant Service as UserServices.java
    participant DB as PostgreSQL (Users & UserForgotPass)
    participant Encoder as BCryptPasswordEncoder

    %% Flow A: Forgot Password Request
    Note over User,DB: Flow A: Forgot Password Recovery
    User->>App: Clicks "Forgot Password?" on LoginScreen
    App->>User: Displays ForgotPasswordScreen
    User->>App: Inputs registered email and clicks "Submit Request"
    App->>Backend: POST /user/forgot-password {"mail": email}
    Note over Backend: SecurityConfig permits route without authentication
    
    Backend->>Service: processForgotPassword(email)
    Service->>DB: repo.findByMail(email)
    
    alt User Not Found
        DB-->>Service: null
        Service-->>Backend: Throws RuntimeException ("User not found with email")
        Backend-->>App: 400 Bad Request
        App-->>User: Displays error message SnackBar
    else User Found
        DB-->>Service: Users entity
        Note over Service: Generates 8-char temp password: UUID.randomUUID().substring(0,8)
        
        %% Audit table insertion
        Service->>DB: forgotPassRepo.save(UserForgotPass [mail, tempPassword, createdAt])
        
        %% Update main user password with BCrypt hash
        Service->>Encoder: encode(tempPass)
        Encoder-->>Service: BCrypt hashed password
        Service->>DB: user.setPassword(hashedPass); repo.save(user)
        
        Service-->>Backend: Returns tempPass
        Backend-->>App: 200 OK {"message": "Temporary password generated. It will take up to 48hrs to verify."}
        App-->>User: Shows "Request Submitted" Dialog & redirects to Login
    end

    %% Flow B: Change Password within Profile
    Note over User,DB: Flow B: Authorized Change Password (Profile Settings)
    User->>App: Opens Profile > Settings > "Change Password"
    User->>App: Enters Current Password & New Password in ChangePasswordDialog
    App->>Backend: POST /user/{userId}/change-password {"oldPassword": "...", "newPassword": "..."} [Header: Authorization: Bearer <jwt>]
    
    Backend->>Backend: checkAuthorization(userId, authentication)
    alt Unauthorized / Target User Mismatch
        Backend-->>App: 403 Forbidden
        App-->>User: Displays authorization error
    else Authorized
        Backend->>Service: changePassword(userId, oldPassword, newPassword)
        Service->>DB: repo.findById(userId)
        DB-->>Service: Users entity
        Service->>Encoder: matches(oldPassword, user.getPassword())
        
        alt Old Password Incorrect
            Encoder-->>Service: false
            Service-->>Backend: Throws RuntimeException ("Current password does not match")
            Backend-->>App: 400 Bad Request ("Current password does not match")
            App-->>User: Displays error SnackBar in dialog
        else Old Password Correct
            Encoder-->>Service: true
            Service->>Encoder: encode(newPassword)
            Encoder-->>Service: New BCrypt hashed password
            Service->>DB: user.setPassword(newHashedPass); repo.save(user)
            DB-->>Service: User updated
            Service-->>Backend: void
            Backend-->>App: 200 OK
            App-->>User: Shows "Password changed successfully" SnackBar & closes dialog
        end
    end
```

# Authentication & Session Management Flow

This sequence diagram depicts how user authentication, JWT generation, secure credential persistence, session expiration validation, and Firebase Cloud Messaging (FCM) token synchronization are handled in DateOn.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant App as DateOn Mobile App (Flutter)
    participant Storage as FlutterSecureStorage (Encrypted Keystore)
    participant Backend as Spring Boot (UserController)
    participant AuthMgr as AuthenticationManager
    participant Jwt as JwtService.java
    participant DB as PostgreSQL (Users)
    participant FCM as Firebase Messaging

    %% Flow A: User Login Flow
    Note over User,DB: Flow A: User Login & Token Acquisition
    User->>App: Inputs Email ("mail") and Password
    App->>Backend: POST /user/login {"mail": email, "password": password}
    Backend->>AuthMgr: authenticate(UsernamePasswordAuthenticationToken)
    AuthMgr->>DB: userDetailsService.loadUserByUsername(mail)
    DB-->>AuthMgr: User with BCrypt password hash
    AuthMgr->>AuthMgr: BCrypt.checkpw(rawPassword, encodedHash)
    
    alt Invalid Credentials
        AuthMgr-->>Backend: BadCredentialsException
        Backend-->>App: 401 Unauthorized ("Invalid email or password")
        App-->>User: Displays error SnackBar
    else Valid Credentials
        AuthMgr-->>Backend: Authentication (authenticated = true)
        Backend->>Jwt: generateToken(email)
        Jwt-->>Backend: Signed JWT Token (claims: sub, iat, exp)
        Backend->>DB: userServices.getUserByMail(email)
        DB-->>Backend: Full Users entity
        Backend-->>App: 200 OK {"token": "<jwt>", "user": {id, name, status, ...}}
        
        %% Secure Storage
        App->>Storage: write("auth_token", "Bearer <jwt>")
        App->>Storage: write("user_id", userId.toString())
        
        %% Register FCM Push Token
        App->>FCM: FirebaseMessaging.instance.getToken()
        FCM-->>App: Device FCM Registration Token
        App->>Backend: POST /user/{userId}/fcm-token {"token": "<fcm_token>"}
        Backend->>DB: user.setFcmToken(token); repo.save(user)
        DB-->>Backend: 200 OK
        Backend-->>App: 200 OK
        
        App->>User: Navigates to MainScreen (Home, Chat, Profile)
    end

    %% Flow B: App Launch & Session Restoration Flow
    Note over User,Storage: Flow B: App Startup Auto-Login & JWT Expiry Check (main.dart)
    User->>App: Launches DateOn App
    App->>Storage: read("auth_token") & read("user_id")
    Storage-->>App: authToken ("Bearer <jwt>"), userId
    
    alt Token or UserId is Null
        App->>User: Directs to LoginScreen
    else Token Exists
        Note over App: Parse JWT Payload: base64Url.decode(tokenParts[1])
        App->>App: Checks 'exp' timestamp against DateTime.now()
        alt JWT is Expired
            App->>Storage: delete("auth_token") & delete("user_id")
            App->>User: Directs to LoginScreen
        else JWT is Valid
            App->>User: Directs to MainScreen (Auto-Login Succeeded)
        end
    end
```

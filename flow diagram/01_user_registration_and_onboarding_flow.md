# User Registration & Onboarding Flow

This sequence diagram illustrates the complete onboarding pipeline for a new user in DateOn: from duplicate credential verification, Firebase SMS Phone OTP validation, user profile registration, answering the 10-question psychological compatibility quiz, setting the custom Icebreaker question, to finalizing registration.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant App as DateOn Mobile App (Flutter)
    participant FB as Firebase Auth (SMS OTP)
    participant Backend as Spring Boot (UserController)
    participant Service as UserServices.java
    participant DB as PostgreSQL (Users, Questions)

    %% Step 1: Pre-validation of duplicate credentials
    Note over User,App: Step 1: Enter Name, Email & Phone Number
    User->>App: Submits Name, Email & Phone
    App->>Backend: GET /user/check-exists?email={email}&phone={phone}
    Backend->>Service: checkUserExists(email, phone)
    Service->>DB: repo.findByMail(email), repo.findByNumber(phone)
    alt Email or Phone Already Taken
        DB-->>Service: Existing user record found
        Service-->>Backend: Returns 409 Conflict ("Email/Phone already exists")
        Backend-->>App: 409 Conflict
        App-->>User: Displays error SnackBar (Stops OTP from sending)
    else Credentials Available
        DB-->>Service: No matching records
        Service-->>Backend: Returns 200 OK ("Available")
        Backend-->>App: 200 OK (Proceed to OTP)
    end

    %% Step 2: Firebase Phone SMS OTP Verification
    Note over User,FB: Step 2: Human Verification via SMS OTP
    App->>FB: verifyPhoneNumber(+91{phone})
    FB-->>User: Sends 6-digit SMS verification code
    User->>App: Inputs 6-digit OTP in OtpVerificationDialog
    App->>FB: PhoneAuthProvider.credential(verificationId, smsCode)
    FB-->>App: PhoneAuthCredential verified (100% Real Human confirmed)

    %% Step 3: Base Profile Creation
    Note over User,DB: Step 3: Initial User Record Creation
    App->>Backend: POST /user/create (UserDto with name, email, phone, gender, dob, workplace, location, bio, interests, password)
    Backend->>Service: createNewUser(Users)
    Service->>Service: BCryptPasswordEncoder.encode(password)
    Service->>DB: repo.save(Users) [status = 'REGISTERING', lock = false]
    DB-->>Service: Saved Users entity with generated ID
    Service-->>Backend: Returns saved user
    Backend-->>App: Returns User with ID (stored in registration state)

    %% Step 4: Psychological Compatibility Quiz
    Note over User,DB: Step 4: 10-Question Compatibility Questionnaire
    loop For each Question (1 to 10)
        User->>App: Selects answer for psychological situational question
        App->>Backend: POST /users/{userId}/questions (QuestionDto with questionText, answerText)
        Backend->>Service: saveQuestion(userId, Question)
        Service->>DB: questionRepository.save(Question linked to user)
        DB-->>Service: Saved Question
        Service-->>Backend: 200 OK
        Backend-->>App: 200 OK
    end

    %% Step 5: Custom Icebreaker Setup
    Note over User,DB: Step 5: Personal Icebreaker Gate Setup
    User->>App: Types or selects custom Icebreaker question
    App->>Backend: POST /user/{userId}/custom-question {"question": "..."}
    Backend->>Service: saveCustomQuestion(userId, questionText)
    Service->>DB: user.setCustomQuestion(questionText); repo.save(user)
    DB-->>Service: Updated user
    Service-->>Backend: 200 OK
    Backend-->>App: 200 OK

    %% Step 6: Profile Finalization & Matchmaking Pool Enrollment
    Note over User,DB: Step 6: Complete Profile
    App->>Backend: POST /user/{userId}/complete
    Backend->>Service: completeProfile(userId)
    Service->>DB: user.setStatus("REGISTERED"); repo.save(user)
    DB-->>Service: Updated User with status="REGISTERED"
    Service-->>Backend: Returns UserDto
    Backend-->>App: 200 OK (Profile Complete)
    App->>User: Navigates to LoginScreen / Auto-login
```

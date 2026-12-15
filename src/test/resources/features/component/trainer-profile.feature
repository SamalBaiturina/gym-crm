@trainer-profile
Feature: Trainer profile (GET, PUT /trainers/{username}, PATCH /trainers/{username}/active)
  A trainer reads and changes only the own profile. The specialization cannot be changed.

  Background:
    Given the trainer "Ivan" "Petrov" with the specialization "YOGA" is registered
    And the trainee "Anna" "Brown" is registered
    And the trainee "Anna.Brown" has the trainers "Ivan.Petrov"

  @positive
  Scenario: A trainer reads the own profile with the trainees
    Given the caller is "Ivan.Petrov"
    When the caller sends GET "/trainers/Ivan.Petrov"
    Then the response status is 200
    And the response field "firstName" is "Ivan"
    And the response field "specialization.name" is "YOGA"
    And the response field "trainees.length()" is "1"
    And the response field "trainees[0].username" is "Anna.Brown"

  @positive
  Scenario: A trainer changes the name; the specialization stays the same
    Given the caller is "Ivan.Petrov"
    When the caller sends PUT "/trainers/Ivan.Petrov" with the body:
      """
      {"firstName": "Ivan", "lastName": "Sidorov", "isActive": true}
      """
    Then the response status is 200
    And the response field "lastName" is "Sidorov"
    And the response field "username" is "Ivan.Petrov"
    And the response field "specialization.name" is "YOGA"

  @negative
  Scenario: A profile change with an empty first name is rejected
    Given the caller is "Ivan.Petrov"
    When the caller sends PUT "/trainers/Ivan.Petrov" with the body:
      """
      {"firstName": "", "lastName": "Petrov", "isActive": true}
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"
    And the error details mention "firstName"

  @positive @security
  Scenario: A deactivated trainer is locked out of the profile
    Given "Ivan.Petrov" has deactivated the account
    And the caller is "Ivan.Petrov"
    When the caller sends GET "/trainers/Ivan.Petrov"
    Then the response status is 403
    And the error type is "FORBIDDEN"

  @negative @security
  Scenario: A trainer may not read the profile of another trainer
    Given the trainer "Olga" "Ivanova" with the specialization "FITNESS" is registered
    And the caller is "Olga.Ivanova"
    When the caller sends GET "/trainers/Ivan.Petrov"
    Then the response status is 403

  @negative @security
  Scenario: A trainee may not read a trainer's profile
    Given the caller is "Anna.Brown"
    When the caller sends GET "/trainers/Ivan.Petrov"
    Then the response status is 403

  @negative @security
  Scenario: A guest may not change a profile
    Given the caller is a guest
    When the caller sends PUT "/trainers/Ivan.Petrov" with the body:
      """
      {"firstName": "Ivan", "lastName": "Sidorov", "isActive": true}
      """
    Then the response status is 401

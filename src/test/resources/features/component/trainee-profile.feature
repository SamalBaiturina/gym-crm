@trainee-profile
Feature: Trainee profile (GET, PUT, DELETE /trainees/{username}, PATCH /trainees/{username}/active)
  A trainee reads, changes and deletes only the own profile. A deactivated trainee can only activate himself again.

  Background:
    Given the trainee "Anna" "Brown" is registered
    And the trainer "Ivan" "Petrov" with the specialization "YOGA" is registered

  @positive
  Scenario: A trainee reads the own profile
    Given the caller is "Anna.Brown"
    When the caller sends GET "/trainees/Anna.Brown"
    Then the response status is 200
    And the response field "username" is "Anna.Brown"
    And the response field "firstName" is "Anna"
    And the response field "isActive" is "true"
    And the response field "trainers.length()" is "0"

  @positive
  Scenario: A trainee changes the profile; the username stays the same
    Given the caller is "Anna.Brown"
    When the caller sends PUT "/trainees/Anna.Brown" with the body:
      """
      {"firstName": "Anna", "lastName": "Smith", "dateOfBirth": "1995-04-12", "address": "Almaty", "isActive": true}
      """
    Then the response status is 200
    And the response field "username" is "Anna.Brown"
    And the response field "lastName" is "Smith"
    And the response field "address" is "Almaty"

  @negative
  Scenario Outline: A profile change without <field> is rejected
    Given the caller is "Anna.Brown"
    When the caller sends PUT "/trainees/Anna.Brown" with the body:
      """
      <body>
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"
    And the error details mention "<field>"

    Examples:
      | field     | body                                                        |
      | lastName  | {"firstName": "Anna", "lastName": "", "isActive": true}     |
      | isActive  | {"firstName": "Anna", "lastName": "Smith"}                  |

  @positive @security
  Scenario: A deactivated trainee is locked out of the profile until he activates himself again
    Given the caller is "Anna.Brown"
    When the caller sends PATCH "/trainees/Anna.Brown/active" with the body:
      """
      {"isActive": false}
      """
    Then the response status is 200
    When the caller sends GET "/trainees/Anna.Brown"
    Then the response status is 403
    When the caller sends PATCH "/trainees/Anna.Brown/active" with the body:
      """
      {"isActive": true}
      """
    And the caller sends GET "/trainees/Anna.Brown"
    Then the response status is 200
    And the response field "isActive" is "true"

  @positive
  Scenario: A deleted trainee loses the account, and the minutes of his upcoming trainings are taken back
    Given the trainee "Anna.Brown" has a training with "Ivan.Petrov" on "2030-06-15" of 60 minutes
    And the caller is "Anna.Brown"
    When the caller sends DELETE "/trainees/Anna.Brown"
    Then the response status is 200
    And a workload record DELETE of 60 minutes on "2030-06-15" is sent for the trainer "Ivan.Petrov"
    When "Anna.Brown" logs in with the right password
    Then the response status is 401

  @positive @edge-case
  Scenario: A training that already took place stays in the trainer's workload when the trainee is deleted
    Given the trainee "Anna.Brown" has a training with "Ivan.Petrov" on "2025-03-10" of 60 minutes
    And the caller is "Anna.Brown"
    When the caller sends DELETE "/trainees/Anna.Brown"
    Then the response status is 200
    And a workload record ADD of 60 minutes on "2025-03-10" is sent for the trainer "Ivan.Petrov"
    But no workload record DELETE is sent for the trainer "Ivan.Petrov"

  @negative @security
  Scenario: A trainee may not read the profile of another trainee
    Given the trainee "Olga" "Ivanova" is registered
    And the caller is "Olga.Ivanova"
    When the caller sends GET "/trainees/Anna.Brown"
    Then the response status is 403
    And the error type is "FORBIDDEN"

  @negative @security
  Scenario: A trainee may not delete another trainee
    Given the trainee "Olga" "Ivanova" is registered
    And the caller is "Olga.Ivanova"
    When the caller sends DELETE "/trainees/Anna.Brown"
    Then the response status is 403
    When "Anna.Brown" logs in with the right password
    Then the response status is 200

  @negative @security @edge-case
  Scenario: A trainer may not use the trainee endpoints, even with the own username
    Given the caller is "Ivan.Petrov"
    When the caller sends GET "/trainees/Ivan.Petrov"
    Then the response status is 403
    And the error type is "FORBIDDEN"

  @negative @security
  Scenario: A guest may not read a profile
    Given the caller is a guest
    When the caller sends GET "/trainees/Anna.Brown"
    Then the response status is 401
    And the error type is "UNAUTHORIZED"

  @negative @security
  Scenario Outline: A token that is <problem> is rejected
    Given the caller has a token of "Anna.Brown" that is "<problem>"
    When the caller sends GET "/trainees/Anna.Brown"
    Then the response status is 401
    And the error type is "UNAUTHORIZED"

    Examples:
      | problem                 |
      | expired                 |
      | signed with another key |
      | revoked by a logout     |
      | not a JWT               |

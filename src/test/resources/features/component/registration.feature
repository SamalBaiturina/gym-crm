@registration
Feature: Registration of trainees and trainers (POST /trainees, POST /trainers)
  Anyone may register, no token is needed. The service makes the username from the first and the last name,
  generates a password and returns both once, together with a token.

  @positive
  Scenario: A trainee registers and gets a username, a password and a token
    Given the caller is a guest
    When the caller sends POST "/trainees" with the body:
      """
      {"firstName": "Anna", "lastName": "Brown", "dateOfBirth": "1995-04-12", "address": "Astana, Mangilik El 10"}
      """
    Then the response status is 200
    And the response field "username" is "Anna.Brown"
    And the response has the field "password"
    And the response has the field "token"

  @positive
  Scenario: A trainer registers with a training type as specialization
    Given the caller is a guest
    When the caller sends POST "/trainers" with the body:
      """
      {"firstName": "Ivan", "lastName": "Petrov", "specializationId": 2}
      """
    Then the response status is 200
    And the response field "username" is "Ivan.Petrov"
    And the response has the field "password"

  @positive
  Scenario: The token from the registration opens the new profile at once
    Given the caller is a guest
    When the caller sends POST "/trainers" with the body:
      """
      {"firstName": "Ivan", "lastName": "Petrov", "specializationId": 2}
      """
    And the caller uses the token from the response
    And the caller sends GET "/trainers/Ivan.Petrov"
    Then the response status is 200
    And the response field "specialization.name" is "YOGA"
    And the response field "isActive" is "true"

  @positive @edge-case
  Scenario: A second person with the same name gets the username with a number
    Given the trainee "Anna" "Brown" is registered
    And the caller is a guest
    When the caller sends POST "/trainers" with the body:
      """
      {"firstName": "Anna", "lastName": "Brown", "specializationId": 1}
      """
    Then the response status is 200
    And the response field "username" is "Anna.Brown1"

  @negative
  Scenario Outline: A trainee registration without <field> is rejected
    Given the caller is a guest
    When the caller sends POST "/trainees" with the body:
      """
      <body>
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"
    And the error details mention "<field>"

    Examples:
      | field     | body                                       |
      | firstName | {"lastName": "Brown"}                      |
      | firstName | {"firstName": "   ", "lastName": "Brown"}  |
      | lastName  | {"firstName": "Anna"}                      |

  @negative
  Scenario: A trainer registration without a specialization is rejected
    Given the caller is a guest
    When the caller sends POST "/trainers" with the body:
      """
      {"firstName": "Ivan", "lastName": "Petrov"}
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"
    And the error details mention "specializationId"

  @negative
  Scenario: A trainer registration with an unknown training type is rejected
    Given the caller is a guest
    When the caller sends POST "/trainers" with the body:
      """
      {"firstName": "Ivan", "lastName": "Petrov", "specializationId": 999}
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"

  @negative
  Scenario: A body that is not valid JSON is rejected
    Given the caller is a guest
    When the caller sends POST "/trainees" with the body:
      """
      {"firstName": "Anna", "lastName":
      """
    Then the response status is 400
    And the error type is "MALFORMED_REQUEST"

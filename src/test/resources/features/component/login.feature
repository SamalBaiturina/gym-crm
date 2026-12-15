@login
Feature: Login, password change and logout (POST /login, PUT /login, POST /logout)
  A user logs in with the username and the password and gets a token for the Authorization: Bearer header.
  After 3 failed logins in a row the username is blocked for 5 minutes. A logged-out token is not accepted any more.

  Background:
    Given the trainee "Anna" "Brown" is registered

  @positive @security
  Scenario: The right password gives a token
    When "Anna.Brown" logs in with the right password
    Then the response status is 200
    And the response has the field "token"

  @negative @security
  Scenario: A wrong password is rejected
    When "Anna.Brown" logs in with the password "wrong-password"
    Then the response status is 401
    And the error type is "UNAUTHORIZED"

  @negative @security
  Scenario: An unknown username is rejected the same way as a wrong password
    When "Nobody.Known" logs in with the password "secret12345"
    Then the response status is 401
    And the error type is "UNAUTHORIZED"

  @negative
  Scenario: A login without a password is rejected
    Given the caller is a guest
    When the caller sends POST "/login" with the body:
      """
      {"username": "Anna.Brown"}
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"
    And the error details mention "password"

  @negative @security @edge-case
  Scenario: After 3 failed logins even the right password is refused for a while
    When "Anna.Brown" fails to log in 3 times
    And "Anna.Brown" logs in with the right password
    Then the response status is 429
    And the error type is "TOO_MANY_ATTEMPTS"
    And the response header "Retry-After" is present

  @positive @security
  Scenario: A user changes the password and logs in with the new one
    Given the caller is "Anna.Brown"
    When the caller "Anna.Brown" changes the password to "NewPassword123"
    Then the response status is 200
    And "Anna.Brown" can log in with the password "NewPassword123"

  @negative @security
  Scenario: A password change with a wrong old password is rejected
    Given the caller is "Anna.Brown"
    When the caller changes the password with the old password "wrong-password" to "NewPassword123"
    Then the response status is 401
    And "Anna.Brown" cannot log in with the password "NewPassword123"

  @negative @security
  Scenario: A password change needs a token
    Given the caller is a guest
    When the caller changes the password with the old password "any-password" to "NewPassword123"
    Then the response status is 401
    And the error type is "UNAUTHORIZED"

  @positive @security
  Scenario: A token is not accepted after the logout
    Given the caller is "Anna.Brown"
    When the caller logs out
    Then the response status is 204
    When the caller sends GET "/trainees/Anna.Brown"
    Then the response status is 401

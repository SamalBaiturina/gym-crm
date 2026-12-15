@training-types
Feature: Training types (GET /training-types)
  Any active user may read the list of training types; the ids are used as the trainer's specialization.

  Background:
    Given the trainee "Anna" "Brown" is registered

  @positive
  Scenario: An active user reads all training types
    Given the caller is "Anna.Brown"
    When the caller sends GET "/training-types"
    Then the response status is 200
    And the response field "length()" is "5"

  @negative @security
  Scenario: A guest may not read the training types
    Given the caller is a guest
    When the caller sends GET "/training-types"
    Then the response status is 401
    And the error type is "UNAUTHORIZED"

  @negative @security
  Scenario: A deactivated user may not read the training types
    Given "Anna.Brown" has deactivated the account
    And the caller is "Anna.Brown"
    When the caller sends GET "/training-types"
    Then the response status is 403

@trainee-trainers
Feature: Trainers of a trainee (GET /trainees/{username}/not-assigned-trainers, PUT /trainees/{username}/trainers)
  A trainee sees the active trainers he does not train with yet and chooses the full list of his trainers.

  Background:
    Given the trainee "Anna" "Brown" is registered
    And the trainer "Ivan" "Petrov" with the specialization "YOGA" is registered
    And the trainer "Olga" "Ivanova" with the specialization "FITNESS" is registered

  @positive
  Scenario: A new trainee has every active trainer in the not-assigned list
    Given the caller is "Anna.Brown"
    When the caller sends GET "/trainees/Anna.Brown/not-assigned-trainers"
    Then the response status is 200
    And the response field "length()" is "2"

  @positive
  Scenario: An assigned trainer leaves the not-assigned list
    Given the caller is "Anna.Brown"
    When the caller sends PUT "/trainees/Anna.Brown/trainers" with the body:
      """
      {"trainers": [{"username": "Ivan.Petrov"}]}
      """
    Then the response status is 200
    And the response field "length()" is "1"
    And the response field "[0].username" is "Ivan.Petrov"
    And the response field "[0].specialization.name" is "YOGA"
    When the caller sends GET "/trainees/Anna.Brown/not-assigned-trainers"
    Then the response field "length()" is "1"
    And the response field "[0].username" is "Olga.Ivanova"

  @positive @edge-case
  Scenario: An empty list removes all trainers
    Given the trainee "Anna.Brown" has the trainers "Ivan.Petrov, Olga.Ivanova"
    And the caller is "Anna.Brown"
    When the caller sends PUT "/trainees/Anna.Brown/trainers" with the body:
      """
      {"trainers": []}
      """
    Then the response status is 200
    And the response field "length()" is "0"

  @negative @edge-case
  Scenario: A deactivated trainer is not offered
    Given "Olga.Ivanova" has deactivated the account
    And the caller is "Anna.Brown"
    When the caller sends GET "/trainees/Anna.Brown/not-assigned-trainers"
    Then the response field "length()" is "1"
    And the response field "[0].username" is "Ivan.Petrov"

  @negative
  Scenario: An unknown trainer cannot be assigned
    Given the caller is "Anna.Brown"
    When the caller sends PUT "/trainees/Anna.Brown/trainers" with the body:
      """
      {"trainers": [{"username": "Nobody.Known"}]}
      """
    Then the response status is 404
    And the error type is "NOT_FOUND"

  @negative
  Scenario: The list of trainers is required
    Given the caller is "Anna.Brown"
    When the caller sends PUT "/trainees/Anna.Brown/trainers" with the body:
      """
      {}
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"
    And the error details mention "trainers"

  @negative @security
  Scenario: A trainee may not change the trainers of another trainee
    Given the trainee "Olga" "Smirnova" is registered
    And the caller is "Olga.Smirnova"
    When the caller sends PUT "/trainees/Anna.Brown/trainers" with the body:
      """
      {"trainers": [{"username": "Ivan.Petrov"}]}
      """
    Then the response status is 403

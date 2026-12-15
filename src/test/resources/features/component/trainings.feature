@trainings
Feature: Trainings (POST /trainings, GET /trainees/{username}/trainings, GET /trainers/{username}/trainings)
  The trainee or the trainer of a training adds it. Every added training is sent to the Trainer Workload service
  as a record in the workload topic: the trainer's username as key, the training as JSON, the transaction id as header.

  Background:
    Given the trainee "Anna" "Brown" is registered
    And the trainer "Ivan" "Petrov" with the specialization "YOGA" is registered

  @positive
  Scenario: A trainee adds a training, and the trainer's workload gets the minutes
    Given the caller is "Anna.Brown"
    When the caller sends POST "/trainings" with the body:
      """
      {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Morning yoga",
       "trainingDate": "2026-12-05", "trainingDuration": 60}
      """
    Then the response status is 200
    And a workload record ADD of 60 minutes on "2026-12-05" is sent for the trainer "Ivan.Petrov"
    And the workload record names the trainer "Ivan" "Petrov" as active
    And the workload record carries the transaction id of the response

  @positive
  Scenario: The trainer of the training may add it too
    Given the caller is "Ivan.Petrov"
    When the caller sends POST "/trainings" with the body:
      """
      {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Evening yoga",
       "trainingDate": "2026-12-06", "trainingDuration": 45}
      """
    Then the response status is 200
    And a workload record ADD of 45 minutes on "2026-12-06" is sent for the trainer "Ivan.Petrov"

  @positive
  Scenario: A trainee filters the own trainings by period
    Given the trainee "Anna.Brown" has a training with "Ivan.Petrov" on "2026-11-20" of 45 minutes
    And the trainee "Anna.Brown" has a training with "Ivan.Petrov" on "2026-12-05" of 60 minutes
    And the caller is "Anna.Brown"
    When the caller sends GET "/trainees/Anna.Brown/trainings?periodFrom=2026-12-01&periodTo=2026-12-31"
    Then the response status is 200
    And the response field "length()" is "1"
    And the response field "[0].trainingDate" is "2026-12-05"
    And the response field "[0].trainingType" is "YOGA"
    And the response field "[0].trainingDuration" is "60"
    And the response field "[0].trainerName" is "Ivan Petrov"

  @positive
  Scenario: A trainer sees the trainings of all his trainees
    Given the trainee "Olga" "Ivanova" is registered
    And the trainee "Anna.Brown" has a training with "Ivan.Petrov" on "2026-12-05" of 60 minutes
    And the trainee "Olga.Ivanova" has a training with "Ivan.Petrov" on "2026-12-07" of 30 minutes
    And the caller is "Ivan.Petrov"
    When the caller sends GET "/trainers/Ivan.Petrov/trainings"
    Then the response status is 200
    And the response field "length()" is "2"

  @positive @edge-case
  Scenario: A period without trainings gives an empty list
    Given the trainee "Anna.Brown" has a training with "Ivan.Petrov" on "2026-12-05" of 60 minutes
    And the caller is "Anna.Brown"
    When the caller sends GET "/trainees/Anna.Brown/trainings?periodFrom=2027-01-01"
    Then the response status is 200
    And the response field "length()" is "0"

  @negative
  Scenario Outline: A training with <problem> is rejected and not sent to the workload service
    Given the caller is "Anna.Brown"
    When the caller sends POST "/trainings" with the body:
      """
      <body>
      """
    Then the response status is 400
    And the error type is "VALIDATION_ERROR"
    And the error details mention "<field>"
    And no workload record is sent for the trainer "Ivan.Petrov"

    Examples:
      | problem               | field            | body                                                                                                                   |
      | a duration of 0       | trainingDuration | {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Yoga", "trainingDate": "2026-12-05", "trainingDuration": 0}   |
      | a negative duration   | trainingDuration | {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Yoga", "trainingDate": "2026-12-05", "trainingDuration": -30} |
      | no name               | trainingName     | {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingDate": "2026-12-05", "trainingDuration": 60}                         |
      | no date               | trainingDate     | {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Yoga", "trainingDuration": 60}                               |

  @negative
  Scenario: A training with an unknown trainer is rejected
    Given the caller is "Anna.Brown"
    When the caller sends POST "/trainings" with the body:
      """
      {"traineeUsername": "Anna.Brown", "trainerUsername": "Nobody.Known", "trainingName": "Yoga",
       "trainingDate": "2026-12-05", "trainingDuration": 60}
      """
    Then the response status is 404
    And the error type is "NOT_FOUND"
    And no workload record is sent for the trainer "Nobody.Known"

  @negative @security
  Scenario: Nobody else may add a training for a trainee and a trainer
    Given the trainee "Olga" "Ivanova" is registered
    And the caller is "Olga.Ivanova"
    When the caller sends POST "/trainings" with the body:
      """
      {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Yoga",
       "trainingDate": "2026-12-05", "trainingDuration": 60}
      """
    Then the response status is 403
    And the error type is "FORBIDDEN"
    And no workload record is sent for the trainer "Ivan.Petrov"

  @negative @security
  Scenario: A deactivated trainee may not add trainings
    Given "Anna.Brown" has deactivated the account
    And the caller is "Anna.Brown"
    When the caller sends POST "/trainings" with the body:
      """
      {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Yoga",
       "trainingDate": "2026-12-05", "trainingDuration": 60}
      """
    Then the response status is 403
    And no workload record is sent for the trainer "Ivan.Petrov"

  @negative @security
  Scenario: A guest may not add trainings
    Given the caller is a guest
    When the caller sends POST "/trainings" with the body:
      """
      {"traineeUsername": "Anna.Brown", "trainerUsername": "Ivan.Petrov", "trainingName": "Yoga",
       "trainingDate": "2026-12-05", "trainingDuration": 60}
      """
    Then the response status is 401

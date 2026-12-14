@integration @training-workload
Feature: Trainings of Gym CRM reach the Trainer Workload service
  Gym CRM and the Trainer Workload service work together: Gym CRM sends every added or deleted training through
  Kafka, the workload service counts the minutes in MongoDB and shows them in its REST API.
  Gym CRM runs in the test, the workload service, Kafka and MongoDB run in Docker.

  Background:
    Given the trainer "Ivan" "Petrov" with the specialization "YOGA" is registered in Gym CRM
    And the trainee "Anna" "Brown" is registered in Gym CRM

  @positive
  Scenario: An added training is counted in the trainer's workload
    When "Anna.Brown" adds a training with "Ivan.Petrov" on "2030-06-15" of 60 minutes
    Then Gym CRM answers 200
    And the Trainer Workload service shows 60 minutes for "Ivan.Petrov" in "2030-06"
    And the Trainer Workload service shows the trainer "Ivan.Petrov" as "Ivan" "Petrov", "ACTIVE"

  @positive
  Scenario: Trainings of several trainees are added up per month
    Given the trainee "Olga" "Ivanova" is registered in Gym CRM
    When "Anna.Brown" adds a training with "Ivan.Petrov" on "2030-06-15" of 60 minutes
    And "Olga.Ivanova" adds a training with "Ivan.Petrov" on "2030-06-20" of 30 minutes
    And "Anna.Brown" adds a training with "Ivan.Petrov" on "2030-07-01" of 45 minutes
    Then the Trainer Workload service shows 90 minutes for "Ivan.Petrov" in "2030-06"
    And the Trainer Workload service shows 45 minutes for "Ivan.Petrov" in "2030-07"

  @positive
  Scenario: The trainer may add the training himself
    When "Ivan.Petrov" adds a training of "Anna.Brown" with "Ivan.Petrov" on "2030-06-15" of 60 minutes
    Then Gym CRM answers 200
    And the Trainer Workload service shows 60 minutes for "Ivan.Petrov" in "2030-06"

  @positive
  Scenario: Deleting a trainee takes the minutes of the upcoming trainings away
    Given the trainee "Olga" "Ivanova" is registered in Gym CRM
    And "Anna.Brown" has added a training with "Ivan.Petrov" on "2030-06-15" of 60 minutes
    And "Olga.Ivanova" has added a training with "Ivan.Petrov" on "2030-06-20" of 30 minutes
    And the Trainer Workload service shows 90 minutes for "Ivan.Petrov" in "2030-06"
    When "Anna.Brown" deletes the own profile
    Then Gym CRM answers 200
    And the Trainer Workload service shows 30 minutes for "Ivan.Petrov" in "2030-06"

  @negative
  Scenario: A training that Gym CRM rejects never reaches the workload service
    When "Anna.Brown" adds a training with "Ivan.Petrov" on "2030-06-15" of 0 minutes
    Then Gym CRM answers 400
    And the Trainer Workload service has no workload for "Ivan.Petrov"

  @negative @security
  Scenario: A training added by a stranger is refused and never counted
    Given the trainee "Olga" "Ivanova" is registered in Gym CRM
    When "Olga.Ivanova" adds a training of "Anna.Brown" with "Ivan.Petrov" on "2030-06-15" of 60 minutes
    Then Gym CRM answers 403
    And the Trainer Workload service has no workload for "Ivan.Petrov"

  @negative @security
  Scenario: The workload service shows the counted minutes only to callers with a service token
    Given "Anna.Brown" has added a training with "Ivan.Petrov" on "2030-06-15" of 60 minutes
    And the Trainer Workload service shows 60 minutes for "Ivan.Petrov" in "2030-06"
    Then the Trainer Workload service refuses to show the workload of "Ivan.Petrov" without a service token

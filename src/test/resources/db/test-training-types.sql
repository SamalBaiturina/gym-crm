-- The training types of the Cucumber scenarios, in the same order as in db/schema.sql, so they get the same ids
-- (FITNESS 1, YOGA 2, ZUMBA 3, STRETCHING 4, RESISTANCE 5). Hibernate creates the tables on H2, then Spring Boot runs
-- this script (spring.jpa.defer-datasource-initialization=true in cucumber-h2.properties).
INSERT INTO training_type (name)
VALUES ('FITNESS'), ('YOGA'), ('ZUMBA'), ('STRETCHING'), ('RESISTANCE');

# be-interview-prep (Set 2)

Backend interview prep assignment, Set 2: five Spring Boot features, each shipped as its own pull request.

## Stack

- Java 17+ (built and tested on Java 21), Spring Boot 3.5
- Maven (wrapper included), H2 in-memory database
- JUnit 5, MockMvc, AssertJ

## Run the app

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

The API starts on `http://localhost:8080`. The H2 console is at `/h2-console` (JDBC URL `jdbc:h2:mem:prepdb`).

## Run the tests

```bash
./mvnw test                                    # all tests
./mvnw test -Dtest=BookControllerTest          # one test class
./mvnw test -Dtest=BookControllerTest#method   # one test method
```

## Questions

| # | Question | PR link |
|---|----------|---------|
| 1 | Library API | [#1](https://github.com/JSDevadathan/be-interview-prep-set2/pull/1) |
| 2 | Expense Tracker | [#2](https://github.com/JSDevadathan/be-interview-prep-set2/pull/2) |
| 3 | File Upload Service | [#3](https://github.com/JSDevadathan/be-interview-prep-set2/pull/3) |
| 4 | API Rate Limiting | |
| 5 | Appointment Booking | |

**Video:**

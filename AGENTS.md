# Development guidance

- Write commit messages as a single plain-language subject, such as `Add search filters`. Omit the message body and prefixes like `feat:` or `fix:`.
- Practice clean code. Use descriptive names, focused methods, explicit dependencies, and simple control flow. Reuse existing code where it fits and explain business constraints that are hard to infer from the code.
- Prefer readable code over micro-optimizations. Fix known scalability problems such as queries inside loops and use measurements to guide other performance work.
- Write focused unit tests for new or changed behavior and bug fixes. Test public behavior and relevant edge cases with JUnit Jupiter. Mock collaborators where needed and keep tests independent of Spring, databases, and the network. Do not add integration tests.

## Spring Boot layers

- **Resource (`controller/`)** handles HTTP routing, request binding, DTO validation, and response status codes. Delegate business logic to services and preserve pagination metadata when mapping responses.
- **Service (`service/`)** owns business rules, access checks, and transaction boundaries. Use constructor injection, keep related writes atomic, and use read-only transactions where appropriate.
- **Repository (`repository/`)** owns persistence and queries. Prefer standard Spring Data JPA methods, then derived queries or JPQL. Apply data scope in queries and fetch related data in bulk when needed.
- **Domain (`domain/`)** holds entities and relationships. Match IDs and column constraints to the schema. Keep lazy associations out of equality, logging, and API responses.
- **Mapper (`mapper/`)** converts entities and DTOs. Use MapStruct with Spring when available, map renamed fields explicitly, and ignore server-owned input fields. Keep business decisions and database access outside mappers.
- **Utility (`util/`)** holds reusable, stateless value transformations. Keep single-use logic local and leave persistence and transaction handling in the appropriate layers.

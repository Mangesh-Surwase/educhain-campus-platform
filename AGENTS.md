# EduChain – Agent Operating Rules

These rules apply to every phase and microservice in this repository (from `docs/EDUCHAIN_MASTER_SPEC.md` Section 0.2 and `docs/UPDATED_FEATURE_PLAN.md`):

1. **Single Source of Truth:** Treat `docs/EDUCHAIN_MASTER_SPEC.md` and `docs/UPDATED_FEATURE_PLAN.md` as the authoritative blueprint. If two sections conflict, the higher chapter number for implementation details wins; ask the human when still unclear.
2. **Exact Naming & Contracts:** Use the exact package names (`com.educhain.<service>`), service names, ports, table names, and API paths defined in the spec and updated feature plan.
3. **Database-per-Service Isolation:** Every microservice owns its own database schema. **No service reads another service's tables.** Cross-service data is obtained through REST (OpenFeign/WebClient) or RabbitMQ events.
4. **Endpoint Quality Standard:** Every endpoint must have request validation, authorization rule (`@RequirePortal` / `@PreAuthorize` / ownership check), OpenAPI annotation, unit test, and happy-path integration test.
5. **No Hard-Coded Secrets:** Never hard-code secrets, keys, or passwords. Use environment variables and `.env.example`.
6. **Flyway-Only Migrations:** All database changes go through Flyway migrations (`V{n}__{description}.sql`). Never use `ddl-auto=update` (always `validate`).
7. **Standard API Envelope:** All APIs return `ApiResponse<T>` (Section 12.1) and use `ApiError` / `ErrorCode` (Section 12.2).
8. **Micro-Phased, Side-by-Side Full-Stack Increments:** Never implement a large service or multiple modules in one go. Break every service + its corresponding functional frontend screens (`frontend/packages/*` and the 3 portals `student-portal`, `mentor-portal`, `admin-portal`) into small sequential sub-phases (`Phase {N}A`, `Phase {N}B`, `Phase {N}C`, ...). Implement **only one sub-phase per turn**, run build and tests, and **stop** for human review and browser testing before proceeding. Prioritize clean, working UI flows first; defer heavy visual polish until all core features work.
9. **Stack Discipline:** Do not add technologies outside Chapter 9 without asking.
10. **Clean, Documented Code:** Prefer simple, readable code over clever code. Add Javadoc to public service methods. Never implement Chapter 23 (Future Scope) items unless explicitly requested.
11. **Local-Only Until Production-Ready:** Keep all work local on this machine. Do **NOT** push anything to GitHub or trigger/rely on remote CI pushes until the entire project is production-ready and the human explicitly instructs to push.

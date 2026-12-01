# Admin project and database instructions

These rules apply to work under `admin/`.

## Project structure

```text
admin/
├── AGENTS.md                         # Agent instructions for this subtree
├── admin_code/                       # Java 17 / Spring Boot 3.3 admin application
│   ├── pom.xml                       # Maven build and dependencies
│   └── src/
│       ├── main/java/com/example/clothingshop/
│       │   ├── controller/           # HTTP endpoints and request handling
│       │   ├── service/              # Business rules and transactions
│       │   ├── repository/           # Oracle SQL/JDBC data access
│       │   ├── dto/, model/          # API data shapes and domain models
│       │   ├── config/               # Spring, web, and security configuration
│       │   ├── integration/          # External-service clients/adapters
│       │   ├── bootstrap/            # Startup and administrative runners
│       │   ├── common/, util/        # Shared helpers and utilities
│       │   └── ClothingShopApplication.java
│       ├── main/resources/
│       │   ├── application.properties # Runtime configuration; do not expose secrets
│       │   └── static/                # Frontend served by Spring Boot
│       │       ├── admin/             # Admin UI and page modules
│       │       ├── auth/              # Login and password recovery
│       │       ├── shared/            # Shared frontend assets
│       │       ├── shop/, store/      # Shop/storefront assets
│       │       └── *.html             # Entry pages
│       └── test/java/                 # Unit, MVC, and Oracle-backed tests
├── js/pages/                          # Separate frontend source area
└── tools/                             # Local scripts, test harnesses, and DB utilities
```

In the Java application, keep HTTP concerns in `controller`, business rules in `service`, and SQL in `repository`. The admin frontend shipped by Spring Boot lives under `admin_code/src/main/resources/static/`; check before editing `admin/js/`, which is a separate source area. Oracle-backed tests may require a configured test database; do not run them against production.

- The canonical Oracle schema and in-place upgrade script is `../sql/ora_schema.sql`. Update it whenever an admin change modifies database objects, constraints, indexes, or persistent data.
- Put new, versioned, incremental SQL migrations in `../sql/migrations/`, outside the admin application's classpath. Never add migrations under `admin/admin_code/src/main/resources/db/migrations/`; do not introduce automatic Flyway/Liquibase execution.
- The canonical schema currently covers V014. Before choosing a version, inspect `sql/migrations/` and use the next unused version (currently V015 if no newer migration exists). Use names like `V015__short_description.sql`.
- Keep the incremental migration and canonical schema consistent: both must produce the same final database state. The migration is for upgrading an already-deployed database; `ora_schema.sql` remains the single script for creating or upgrading the schema in one SQL Developer run.
- Preserve existing business data. Make scripts safe to rerun where practical, guard existing objects/columns, and stop with a clear error rather than guessing when existing data is ambiguous. Include any required backfill in both paths.
- Do not add schema dumps, sample data, credentials, or environment-specific values. Do not run schema-changing SQL against a real database without explicit authorization, a backup, and the normal DBA procedure.
- Database scripts are run manually as `CLOTHING_SHOP` in SQL Developer using Run Script (F5); Spring Boot must not execute them at startup.

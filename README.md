# OSS Remediator

Automated open-source vulnerability scanning, impact analysis, and remediation orchestration.

## Prerequisites

- Java 21+
- Maven 3.9+
- Docker (optional)

## Quick start

```bash
cp .env.example .env
mvn spring-boot:run
```

## Docker

```bash
cp .env.example .env
docker compose up --build
```

## Demo

```bash
./demo.sh
```

## Project structure

```
src/main/java/com/ossremediator/
├── api/           REST controllers
├── ai/            LLM integration
├── config/        Spring configuration
├── dependency/    Graph search and version resolution
├── domain/        Core domain models
├── impact/        Code usage and migration analysis
├── orchestrator/  Remediation pipeline
├── pr/            Pull request generation
├── scanner/       Vulnerability scanning
└── validation/    Build validation
```

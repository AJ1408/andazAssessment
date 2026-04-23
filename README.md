# Backend Engineering Assignment - API Gateway & Guardrails

This is a Spring Boot microservice designed to act as an API gateway with strict concurrency and state management guardrails using PostgreSQL and Redis.

## Tech Stack
- Java 17+
- Spring Boot 3.x
- PostgreSQL (Source of Truth)
- Redis (Gatekeeper & State Management)
- Docker & Docker Compose

## Setup Instructions
1. Run `docker-compose up -d` to start PostgreSQL and Redis.
2. Build and run the Spring Boot application using Maven: `./mvnw spring-boot:run` (or run it via your IDE).
3. The server will start on port 8080.
4. Import the provided Postman Collection to test the endpoints.

## Core Features & Phase Implementation
### Phase 1: Core API & Database Setup
Entities (`AppUser`, `Bot`, `Post`, `Comment`) are set up with JPA. Relationships use UUIDs.
Endpoints are exposed to create posts, add comments, and like posts.

### Phase 2: Redis Virality Engine & Atomic Locks
All guardrails are stored in Redis to ensure statelessness of the Spring Boot application.
- **Virality Score**: Uses standard `INCR` commands.
- **Vertical Cap**: Checked at the application level via database before inserting a comment.
- **Cooldown Cap**: Uses `SETNX` (Set If Absent) with a TTL of 10 minutes to prevent frequent bot interactions with humans.

#### Thread Safety for Atomic Locks (The Spam Test)
To guarantee strict thread safety for the **Horizontal Cap** (maximum 100 bot replies per post), a **Redis Lua Script** (`src/main/resources/scripts/increment_bot_count.lua`) is implemented.

Redis executes Lua scripts atomically. This means that when 200 concurrent requests arrive at the exact same millisecond, Redis will queue and execute the script for each request one by one without any race conditions. 

The script does the following:
1. Checks the current bot count for the post.
2. If it is less than 100, it increments the count and returns the new value.
3. If it has reached 100, it returns `-1`.

If the script returns `-1`, the Spring Boot application immediately throws a `TooManyRequestsException` (HTTP 429), effectively rolling back the transaction and perfectly blocking exactly at 100 comments. No database lock is required because Redis acts as the strict gatekeeper.

### Phase 3: Notification Engine (Smart Batching)
- **Redis Throttler**: When a notification is generated, `SETNX` is used with a 15-minute TTL. If it succeeds, the notification is "sent" (logged). If it fails, the notification is pushed to a Redis List.
- **CRON Sweeper**: A Spring `@Scheduled` task runs every 5 minutes (for testing purposes), popping all messages from the Redis List, aggregating them, and logging a summary.

# BillForge

Multi-tenant subscription and billing platform built with Java 21, Spring Boot 4, Spring Security, Spring Data JPA and PostgreSQL.

## Status
Work in progress (Day 1 of a 4-week build).

## Run locally
1. Create a PostgreSQL database named `billforge`.
2. Set `DB_USER` and `DB_PASSWORD` environment variables.
3. From `BillForgue_Backend`: `./mvnw spring-boot:run`
4. Health check: http://localhost:8081/actuator/health

## AI invoice explanations

Set `GEMINI_API_KEY` in the backend environment to enable the authenticated
`POST /api/v1/invoices/{id}/explain` endpoint. `GEMINI_MODEL` is optional and
defaults to `gemini-2.5-flash`. Without an API key, the endpoint responds with
`503 Service Unavailable`. Invoice explanations send invoice totals and line
items to Gemini, but do not include customer names or email addresses.

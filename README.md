# Fintech Wallet Platform

A backend-focused fintech wallet application built using Java, Spring Boot, Spring Security, JWT, PostgreSQL, RabbitMQ, and Spring Cloud Gateway.

## Architecture

```mermaid
flowchart TD
    Client[Client / Frontend] --> Gateway[API Gateway :8085]

    Gateway --> Auth[Auth Service :8081]
    Gateway --> Wallet[Wallet Service :8082]
    Gateway --> Notification[Notification Service :8083]

    Auth --> AuthDB[(auth_db)]
    Wallet --> WalletDB[(wallet_db)]
    Notification --> NotificationDB[(notification_db)]

    Wallet --> Outbox[Transactional Outbox]
    Outbox --> RabbitMQ[RabbitMQ]
    RabbitMQ --> Notification

```

## Overview

The Fintech Wallet Platform is a microservices-based backend application that provides secure wallet management, financial transactions, and asynchronous notifications.

## Implemented Features

### Authentication Service
- User registration and login.
- BCrypt password hashing.
- JWT-based authentication.
- Access and refresh token support.
- Refresh token endpoint.
- Protected user profile endpoint.

### Wallet Service
- Wallet creation with INR currency.
- Wallet balance and details.
- Deposit and withdrawal operations.
- Wallet-to-wallet transfers.
- Transaction history with pagination and filters.
- Transaction reference lookup.
- Monthly wallet dashboard and summaries.
- Database transaction management and wallet locking.

### Notification Service
- Asynchronous notification processing through RabbitMQ.
- Notification history and pagination.
- Unread notification count.
- Mark individual notification as read.
- Mark all notifications as read.
- Duplicate event prevention using event IDs.

### Messaging Reliability
- Transactional Outbox Pattern.
- Scheduled outbox event publishing.
- RabbitMQ publisher confirms and publisher returns.
- Persistent message publishing.
- Retry queues with configurable delays.
- Dead Letter Queue (DLQ).
- Manual message acknowledgements.
- Idempotent notification processing.
- Graceful application shutdown.
- RabbitMQ queue monitoring and alert thresholds.

## Technology Stack

| Category | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot |
| Security | Spring Security, JWT, BCrypt |
| API Gateway | Spring Cloud Gateway MVC |
| Database | PostgreSQL |
| Messaging | RabbitMQ |
| ORM | Spring Data JPA, Hibernate |
| Build | Maven |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| API Testing | Postman |
| Version Control | Git, GitHub |
| Containerization | Docker (RabbitMQ) |

## Microservices

| Service | Port | Database | Responsibility |
|---|---:|---|---|
| API Gateway | 8085 | — | Request routing |
| Auth Service | 8081 | auth_db | Authentication |
| Wallet Service | 8082 | wallet_db | Wallet and transactions |
| Notification Service | 8083 | notification_db | Notifications |

## API Reference

All APIs can be accessed through the API Gateway at `http://localhost:8085`.

### Authentication APIs

| Method | Endpoint | Description | Authentication |
|---|---|---|---|
| POST | `/auth/register` | Register user | No |
| POST | `/auth/login` | Login | No |
| POST | `/auth/refresh` | Refresh tokens | No |
| GET | `/auth/profile` | Get user profile | Yes |

### Wallet APIs

| Method | Endpoint | Description |
|---|---|---|
| POST | `/wallet/create` | Create wallet |
| GET | `/wallet/me` | Get current user's wallet |
| GET | `/wallet/me/balance` | Get current balance |
| POST | `/wallet/deposit` | Deposit money |
| POST | `/wallet/withdraw` | Withdraw money |
| POST | `/wallet/transfer` | Transfer money |
| GET | `/wallet/transactions` | Get transaction history |
| GET | `/wallet/transactions/{reference}` | Get transaction by reference |
| GET | `/wallet/dashboard` | Get wallet dashboard |
| GET | `/wallet/balance/{userId}` | Get balance by user ID |

Transaction history supports `page`, `size`, `type`, `from`, and `to` query parameters. Dashboard supports a `months` parameter.

### Notification APIs

| Method | Endpoint | Description |
|---|---|---|
| GET | `/notifications` | Get notifications |
| GET | `/notifications/unread-count` | Get unread count |
| PATCH | `/notifications/{id}/read` | Mark notification as read |
| PATCH | `/notifications/read-all` | Mark all notifications as read |


---

## API Request Examples

### 1. Register User

`POST /auth/register`

```json
{
  "fullName": "Rahul Sharma",
  "email": "rahul@example.com",
  "password": "StrongPassword123"
}
```

### 2. Login

`POST /auth/login`

```json
{
  "email": "rahul@example.com",
  "password": "StrongPassword123"
}
```

### 3. Create Wallet

`POST /wallet/create`

```json
{
  "currency": "INR"
}
```

### 4. Deposit Money

`POST /wallet/deposit`

```json
{
  "amount": 1000.00,
  "description": "Initial deposit"
}
```

### 5. Withdraw Money

`POST /wallet/withdraw`

```json
{
  "amount": 500.00,
  "description": "Cash withdrawal"
}
```

### 6. Transfer Money

`POST /wallet/transfer`

```json
{
  "receiverWalletNumber": "WALLET123456",
  "amount": 250.00,
  "description": "Personal transfer"
}
```

### 7. Refresh Token

`POST /auth/refresh`

```json
{
  "refreshToken": "<your-refresh-token>"
}
```
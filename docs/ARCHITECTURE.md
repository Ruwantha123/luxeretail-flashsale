# Architecture and pipeline

## Application
```mermaid
flowchart TD
  A[Global shoppers] -->|HTTPS| C[CloudFront CDN]
  C --> B[Private S3: static website]
  A -->|REST HTTPS| G[API Gateway]
  G --> I[Spring Boot Inventory API - Lambda]
  G --> O[Spring Boot Order API - Lambda]
  I --> D[(DynamoDB Inventory)]
  I --> K[Secrets Manager: admin token]
  O --> T[(DynamoDB Orders)]
  O --> Q[SQS Orders]
  Q --> W[Java Lambda Order Worker]
  Q --> F[Dead Letter Queue]
  W -->|Atomic transaction| D
  W -->|Confirm or reject| T
  I --> L[CloudWatch]
  O --> L
  W --> L
```

## CI/CD
```mermaid
flowchart TD
  A[Git push] --> B[Maven build and unit tests]
  B --> C[SonarQube quality gate]
  C -->|Pass| D[Build 2 Docker images]
  C -->|Fail| X[Stop deployment]
  D --> E[Trivy image security scan]
  E -->|Fail| X
  E -->|Pass| F[Push to Amazon ECR]
  F --> G[AWS SAM and CodeDeploy]
  G --> H[Canary 10 percent for 5 minutes]
  H -->|Healthy| I[100 percent new API version]
  H -->|Alarm| J[Rollback]
```

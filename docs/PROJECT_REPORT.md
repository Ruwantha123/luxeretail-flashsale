# EEI6369 – Cloud Computing Mini Project
## Case Study 4: E-Commerce & Smart Retail
### LuxeRetail – Global Flash Sale Inventory & Order Microservice

The Open University of Sri Lanka  
Department of Electrical and Computer Engineering

Group number: __________________  
Group members and registration numbers: __________________  
Submission date: 14 December 2026

**Project status:** This is a prepared student prototype with source code and AWS deployment configuration. Live AWS deployment, security scans, measured performance and regional failover remain to be demonstrated. Replace the evidence checklist with your actual screenshots and results before submission.

## 1. Introduction
LuxeRetail Group runs a global 24-hour flash sale. Its original Java monolithic inventory system experiences high concurrent checkout traffic. During the sale, the system can become slow or crash, resulting in failed orders and inconsistent inventory.

The aim of this project is to design a small cloud-based solution that can accept more concurrent requests and scale down when the sale ends. The application separates inventory management and order management into Java Spring Boot REST APIs. Instead of Azure, this prototype uses Amazon Web Services (AWS), as instructed for our case study.

The scope is intentionally small. Shoppers view three sample products, place an order and check its status. No payment gateway or personal customer information is included.

## 2. Java Microservice and Cloud Architecture (25%)
The Inventory API reads the available stock of an item and provides a protected administration endpoint to update stock. The Order API accepts an ID, product code and quantity, saves the order as PENDING and sends the order ID to Amazon SQS. The worker reads it and checks stock. If sufficient stock is available, the order becomes CONFIRMED; otherwise it becomes REJECTED.

| Method | Endpoint | Function |
|---|---|---|
| GET | /inventory/{sku} | View stock |
| PUT | /inventory/{sku} | Update stock; requires admin token |
| POST | /orders | Create order and enqueue |
| GET | /orders/{id} | Check status |

Architecture:
- Global shoppers access a basic static storefront from a private S3 bucket using Amazon CloudFront.
- Amazon API Gateway routes HTTPS requests to the two Spring Boot APIs.
- AWS Lambda runs the Java applications from Docker images using the AWS Serverless Java Container adapter.
- DynamoDB stores stock and orders in two tables.
- Amazon SQS separates the checkout request from order completion; a Java Lambda worker consumes messages.
- CloudWatch receives logs and metrics, and Secrets Manager stores the generated admin token.

See ARCHITECTURE.md for application and pipeline diagrams.

### Managed compute compared with virtual machines
| AWS Lambda (chosen managed serverless hosting) | Amazon EC2 with Auto Scaling |
|---|---|
| Executes code on demand; no user-managed servers | Requires configuration and maintenance of VM operating systems |
| Concurrent executions scale horizontally within AWS limits | Scale out by adding instances, with startup delay |
| No application execution charge when no invocations run (other resources still incur costs) | Running instances are billed even if idle |
| Java container cold starts may add latency | Warm servers can give steadier latency if sufficient instances run |

Lambda meets the workload's intermittent demand and scale-to-zero intent better than keeping VM instances continuously running. CloudFront caches static assets globally. To approach the case study's under-two-second response target, keep the API small, monitor p95 latency, set API throttling and optionally use scheduled provisioned concurrency during the sale. Provisioned concurrency costs money and may reduce cold starts, but does not guarantee all requests finish in under two seconds. Set it back to zero after peak hours. Actual end-to-end times must be measured.

## 3. DevSecOps CI/CD Automation (25%)
Our workflow in .github/workflows/devsecops.yml is configured to automate the stages after credentials and SonarQube settings are provided:
1. Developer pushes Java source code to GitHub.
2. Maven builds both modules and runs JUnit validation tests.
3. SonarQube examines code quality and security; a failing quality gate stops deployment.
4. Docker builds the two Lambda-compatible container images.
5. Trivy scans each image for high and critical vulnerabilities; a failing scan stops deployment.
6. Scanned images are uploaded to Amazon ECR with the unique Git commit SHA.
7. AWS SAM deploys resources. CodeDeploy gradually shifts API traffic to the new Lambda versions using the live alias, with 10% canary traffic for five minutes and rollback on configured Lambda error alarms.
8. The static frontend is uploaded to S3 and the CloudFront cache invalidated.

The first deployment has no earlier version to receive traffic; later deployments use the canary strategy. This is intended to avoid a complete API shutdown during updates, but zero downtime has not yet been demonstrated.

## 4. Security, IAM and Secrets Management (20%)
The admin token is generated and stored in AWS Secrets Manager. The Inventory API reads it at runtime and checks it against the supplied admin header. No token is stored in the Java code or frontend. The inventory role can access the inventory table and the secret; the order role can access its order table and send SQS messages; the worker can read the queue and update both tables. The GitHub deployment role uses OpenID Connect rather than permanent keys in the repository.

HTTPS protects the API and website in transit. DynamoDB, S3 and SQS have managed encryption at rest. The S3 website bucket is private, and CloudFront's origin access control allows only the authorised distribution to retrieve files. Authentication of normal shoppers is out of scope: a production system should implement customer identity and authorisation, restrict CORS, validate ownership of orders, use WAF/rate limits and strengthen IAM policies.

Under the AWS Shared Responsibility Model, AWS manages security of data centres, physical servers and managed cloud infrastructure. Our team manages security of Java code, dependencies, data, IAM permissions, secrets and cloud resource configuration.

## 5. Data Management and Resilience (15%)
DynamoDB stores current stock and order records for fast access, using on-demand capacity and point-in-time recovery. The SQS standard queue buffers incoming orders; it can deliver duplicates, so the worker checks PENDING status and uses an atomic transaction to deduct stock and confirm the order. The same order ID is not processed twice. A dead-letter queue receives repeatedly failing messages. For rare send failures the client retries using the same ID, which may enqueue the pending order again safely. A production system should also use a durable outbox or reconciliation job to recover all pending orders regardless of client retries.

A simple data storage plan is:
| Data | Storage |
|---|---|
| Website and actively used files (hot) | S3 Standard |
| Infrequently accessed historical exports (cool) | S3 Standard-IA after 30 days |
| Long-term historical export archive (archive) | S3 Glacier Deep Archive after 180 days |
| Current inventory and orders | DynamoDB |

The lifecycle policy is configured for the archive/ prefix of the private archive bucket; recurring export is proposed, not automated. Archived data can take hours to retrieve and should not be used for live checkout.

### Proposed multi-region disaster recovery
Primary Region: ap-south-1 (Mumbai); standby Region: ap-southeast-1 (Singapore).
For a full implementation, replicate DynamoDB tables to a standby region, replicate ECR images and S3 data, and deploy the same infrastructure in the standby region. Keep only one active order-writing region to minimise conflicts; validate replication state before controlled failover. SQS queues are regional, so recreate the queue in the other region and recover unprocessed PENDING orders from the replicated order table. Use a health-checked API domain and Route 53 DNS failover; test switching back. Cross-region replication may be asynchronous and transactions within a region do not replicate atomically.

RTO target: within 30 minutes. RPO target: no more than five minutes of data loss. These are proposed design targets, not guaranteed or measured recovery times. The deployed prototype template enables single-region recovery with DynamoDB PITR; the second-region setup is a proposed extension to control student costs.

## 6. Cloud FinOps and Observability (15%)
Three cost rules:
1. Scale to demand: use Lambda on demand, limit API requests (50/s demo rate, 100 burst), limit worker concurrency to five, and monitor duration, concurrency and queue backlog. Increase limits only after testing and confirming cost.
2. Configure AWS Budgets for an agreed monthly amount (example USD 10) with actual-cost thresholds at 50% and 80%, and a forecasted-cost alert at 100%. Alerts are not a strict spending cap and costs can exceed the target.
3. Use the Project=LuxeRetail tag and an Environment=StudentDemo tag on functions to identify expenses. Remove unused resources and set short log retention once evidence is captured.

CloudWatch provides metrics such as API latency, invocations, Lambda duration, errors, throttles and concurrent executions. The template configures Lambda error alarms and SQS oldest-message-age alarm; X-Ray tracing is enabled for Lambda. The team should review logs without exposing secrets and capture monitoring evidence.

For the two-second performance requirement, use a modest concurrent GET test and report measured p95 response time and errors. Cold starts, traffic origin and DynamoDB contention should be considered. No test values are invented.

## 7. Testing and evidence (complete after implementation)
| Test | Expected result | Actual result |
|---|---|---|
| GET inventory | Initial stock shown | Pending |
| Submit valid order | PENDING then CONFIRMED | Pending |
| Submit quantity above stock | REJECTED; stock unchanged | Pending |
| Repeat same order ID | No duplicate decrement | Pending |
| Admin PUT without token | 403 | Pending |
| Maven, SonarQube, Trivy | Pass gates before deployment | Pending |
| CloudWatch & budget | Metrics and alarms visible | Pending |
| Concurrent GET latency | Record actual p95 and error percentage | Pending |

Add actual evidence screenshots and test details here. Do not present the offline simulation as a deployed application.

## 8. Conclusion
The proposed solution separates a flash-sale inventory backend into two basic Java microservices and a queue worker. AWS-managed services support independent scaling, secure credential storage and monitoring. The prototype focuses on practical cloud computing concepts rather than advanced retail features. The application can be evaluated using live API requests, cloud logs and the CI/CD workflow. Multi-region resilience and performance targets require further deployment and testing.

## References
- The Open University of Sri Lanka. EEI6369 Cloud Computing Student Case Study Workbook, Case Study 4 and assessment rubric.
- AWS. Deploy Java Lambda functions with container images. https://docs.aws.amazon.com/lambda/latest/dg/java-image.html
- AWS. Lambda concurrency. https://docs.aws.amazon.com/lambda/latest/dg/lambda-concurrency.html
- AWS. Canary deployment with weighted aliases. https://docs.aws.amazon.com/lambda/latest/dg/configuring-alias-routing.html
- AWS. DynamoDB transactions. https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/transaction-apis.html
- AWS. DynamoDB point-in-time recovery. https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/Point-in-time-recovery.html
- AWS. Using Lambda with SQS. https://docs.aws.amazon.com/lambda/latest/dg/with-sqs.html
- AWS. Amazon S3 storage classes. https://docs.aws.amazon.com/AmazonS3/latest/userguide/storage-class-intro.html
- AWS. AWS Budgets. https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-managing-costs.html
- Spring. AWS Lambda adapter and Spring Boot Web support. https://docs.spring.io/spring-cloud-function/reference/adapters/aws-intro.html

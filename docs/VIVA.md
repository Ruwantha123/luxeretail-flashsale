# Short viva preparation
Use your own words. Be ready to show your real deployment evidence.

1. **What problem does LuxeRetail have?** Too many shoppers place orders at once, causing its monolithic backend to fail.
2. **Why split into microservices?** Stock and order processing can run and scale independently; one component is easier to update.
3. **Why AWS Lambda instead of EC2?** Lambda executes on demand without managing servers. Idle application invocations do not incur execution charges. EC2 needs OS/server maintenance and may have idle charges. Java cold starts are a drawback.
4. **Where does Spring Boot run?** Two container images hosted as Lambda functions with the Serverless Java Container adapter. API Gateway routes REST requests.
5. **Why CloudFront?** It caches static website assets near customers; dynamic API performance still requires measurement.
6. **Why SQS?** Orders can wait in a queue instead of overwhelming the processing service. The API quickly responds PENDING; a worker confirms or rejects later.
7. **How do you prevent overselling?** The DynamoDB transaction checks stock >= quantity and pending status, then deducts stock and confirms the order atomically within the Region.
8. **What if SQS delivers the same order twice?** The worker checks status and the transaction checks PENDING. A processed order will not deduct stock twice.
9. **Why use Secrets Manager?** The admin token is fetched at runtime using the inventory function IAM role. It is not written in code.
10. **What is IAM?** Permissions for users, services and deployment roles. Inventory, order and worker roles have different access; GitHub uses OIDC.
11. **What does DevSecOps mean here?** Security and quality checks are built into the automated pipeline before deployment.
12. **What if SonarQube or Trivy finds a problem?** The gate fails; no deployment. Fix the issue and rerun.
13. **How is downtime reduced when updating?** API functions have published versions and a live alias. CodeDeploy sends 10% to the new version for five minutes then rolls forward or back on configured Lambda alarms. It is a design for low-disruption deployment, not a measured guarantee.
14. **What is RTO/RPO?** RTO is maximum target time to recover service. RPO is maximum target amount of data loss expressed as time. Our proposed regional DR targets are 30 minutes and 5 minutes, respectively; not tested.
15. **How do you reduce the bill?** Lambda on-demand scaling, limit API/worker concurrency, budget alerts and project tags. Budgets notify, not automatically cap.
16. **How do you monitor the service?** CloudWatch metrics, logs and alarms; X-Ray tracing. Watch API latency, 5xx, Lambda errors/throttles and SQS queue age.
17. **What does shared responsibility mean?** AWS protects physical facilities and managed infrastructure; we protect application code, data, IAM roles and configuration.
18. **Which features actually work?** Show real tested features only. Explain untested disaster recovery and latency goals honestly.

## Suggested team division
- Member 1: Architecture / Inventory API / AWS Lambda + API Gateway.
- Member 2: Order API / DynamoDB transaction / SQS worker.
- Member 3: GitHub Actions / Maven / SonarQube / Trivy / security.
- Member 4: Deployment / monitoring / cost / resilience and demo.
All members should understand every criterion.

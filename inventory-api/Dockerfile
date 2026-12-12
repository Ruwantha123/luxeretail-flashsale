FROM public.ecr.aws/lambda/java:21
COPY target/classes/ ${LAMBDA_TASK_ROOT}/
COPY target/dependency/*.jar ${LAMBDA_TASK_ROOT}/lib/
CMD ["com.amazonaws.serverless.proxy.spring.SpringDelegatingLambdaContainerHandler"]

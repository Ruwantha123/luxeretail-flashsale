package lk.ousl.luxeretail;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import static lk.ousl.luxeretail.OrderController.text;
import static lk.ousl.luxeretail.OrderController.number;

// SQS invokes this worker. Transaction prevents negative stock and duplicate deductions.
public class OrderWorker implements RequestHandler<SQSEvent, Void> {
    private final DynamoDbClient db = DynamoDbClient.create();
    private final String orders = System.getenv("ORDER_TABLE");
    private final String inventory = System.getenv("INVENTORY_TABLE");

    @Override
    public Void handleRequest(SQSEvent event, Context context) {
        for (var message : event.getRecords()) process(message.getBody(), context);
        return null;
    }

    private void process(String id, Context context) {
        var key = Map.of("orderId", text(id));
        var order = db.getItem(r -> r.tableName(orders).key(key).consistentRead(true)).item();
        if (order.isEmpty() || !"PENDING".equals(order.get("status").s())) return;
        String sku = order.get("sku").s();
        int quantity = Integer.parseInt(order.get("quantity").n());
        var stockUpdate = Update.builder().tableName(inventory).key(Map.of("sku", text(sku)))
            .updateExpression("SET stock = stock - :qty").conditionExpression("stock >= :qty")
            .expressionAttributeValues(Map.of(":qty", number(quantity))).build();
        var orderUpdate = Update.builder().tableName(orders).key(key)
            .updateExpression("SET #s = :confirmed").conditionExpression("#s = :pending")
            .expressionAttributeNames(Map.of("#s", "status"))
            .expressionAttributeValues(Map.of(":confirmed", text("CONFIRMED"), ":pending", text("PENDING"))).build();
        try {
            db.transactWriteItems(r -> r.transactItems(List.of(
                TransactWriteItem.builder().update(stockUpdate).build(),
                TransactWriteItem.builder().update(orderUpdate).build())));
            context.getLogger().log("Confirmed order " + id);
        } catch (TransactionCanceledException e) {
            var reasons = e.cancellationReasons();
            if (reasons.size() > 1 && "ConditionalCheckFailed".equals(reasons.get(1).code())) return;
            if (!reasons.isEmpty() && "ConditionalCheckFailed".equals(reasons.get(0).code())) {
                try {
                    db.updateItem(r -> r.tableName(orders).key(key).updateExpression("SET #s = :rejected")
                        .conditionExpression("#s = :pending").expressionAttributeNames(Map.of("#s", "status"))
                        .expressionAttributeValues(Map.of(":rejected", text("REJECTED"), ":pending", text("PENDING"))));
                } catch (ConditionalCheckFailedException ignored) { /* another worker completed it */ }
                context.getLogger().log("Rejected insufficient-stock order " + id);
                return;
            }
            throw e; // SQS retries transient failures; DLQ handles repeated failures.
        }
    }
}

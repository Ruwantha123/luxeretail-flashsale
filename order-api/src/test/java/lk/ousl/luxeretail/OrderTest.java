package lk.ousl.luxeretail;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class OrderTest {
    @Test void validatesOrders() {
        assertTrue(OrderController.validOrder(new OrderController.OrderInput("order-1", "BAG-01", 2)));
        assertFalse(OrderController.validOrder(new OrderController.OrderInput("order-1", "BAG-01", 0)));
        assertFalse(OrderController.validOrder(new OrderController.OrderInput("order-1", "BAG-01", 11)));
        assertFalse(OrderController.validOrder(new OrderController.OrderInput("", "BAG-01", 2)));
    }
}

package lk.ousl.luxeretail;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class InventoryTest {
    @Test void validatesStock() {
        assertTrue(InventoryController.validStock(new InventoryController.StockInput("Bag", 10)));
        assertFalse(InventoryController.validStock(new InventoryController.StockInput("Bag", -1)));
        assertFalse(InventoryController.validStock(new InventoryController.StockInput("", 10)));
    }
}

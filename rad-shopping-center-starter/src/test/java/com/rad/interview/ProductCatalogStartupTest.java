package com.rad.interview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rad.interview.model.orders.PurchaseOrder;
import jakarta.persistence.EntityManager;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:producttest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class ProductCatalogStartupTest {
    @Autowired
    private JdbcTemplate database;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void suppliedOrderEntitiesPersistAnOrderAndItsItems() {
        var order = new PurchaseOrder("Example", "example-key");
        order.addItem("ETX-2i-400G", 2);
        entityManager.persist(order);
        entityManager.flush();
        Long id = order.getId();
        entityManager.clear();

        var saved = entityManager.find(PurchaseOrder.class, id);
        assertThat(saved.getCustomerName()).isEqualTo("Example");
        assertThat(saved.getIdempotencyKey()).isEqualTo("example-key");
        assertThat(saved.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isNotNull();
            assertThat(item.getSku()).isEqualTo("ETX-2i-400G");
            assertThat(item.getQuantity()).isEqualTo(2);
        });
    }

    @Test
    @Transactional
    void suppliedSchemaAllowsMissingKeysButRejectsDuplicateKeys() {
        database.update("INSERT INTO orders (customer_name) VALUES (?)", "First");
        database.update("INSERT INTO orders (customer_name) VALUES (?)", "Second");
        database.update("INSERT INTO orders (customer_name, idempotency_key) VALUES (?, ?)", "First", "same-key");
        assertThatThrownBy(() -> database.update(
                "INSERT INTO orders (customer_name, idempotency_key) VALUES (?, ?)", "Second", "same-key"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void flywayCreatesFullCatalogWithLocalImagesAndPreservesOriginalInventory() throws Exception {
        var catalog = database.queryForList("select sku, family, image_url, product_url from products");
        assertThat(catalog).hasSize(41);
        assertThat(database.queryForObject("select count(*) from inventory", Integer.class))
                .isEqualTo(catalog.size());
        assertThat(catalog).extracting(product -> product.get("family")).containsOnly(
                "Broadband Wireless", "Carrier Ethernet Access Devices and Routers",
                "Industrial Cellular Routers", "IoT Gateways", "Network Management",
                "Multiservice Devices and Routers", "Smart SFPs");
        for (var product : catalog) {
            assertThat(database.queryForObject("select count(*) from inventory where sku = ?",
                    Integer.class, product.get("sku"))).isEqualTo(1);
            assertThat((String) product.get("product_url")).startsWith("https://www.rad.com/product/");
            try (var image = getClass().getResourceAsStream("/static" + product.get("image_url"))) {
                assertThat(image).as("Bundled image for %s", product.get("sku")).isNotNull();
                assertThat(IOUtils.readFully(image, 8)).containsExactly(
                        (byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G',
                        (byte) 13, (byte) 10, (byte) 26, (byte) 10);
            }
        }
        assertThat(database.queryForObject("select image_url from products where sku = ?",
                String.class, "ETX-2i-100G"))
                .isEqualTo("/images/etx-2i-100g.png");
        assertThat(database.queryForObject("select available from inventory where sku = ?",
                Integer.class, "ETX-2i-100G"))
                .isEqualTo(14);
    }
}

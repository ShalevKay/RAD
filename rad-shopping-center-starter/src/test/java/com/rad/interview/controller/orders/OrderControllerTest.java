package com.rad.interview.controller.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// Runs against its own Flyway-seeded H2 database. Tests compare stock before/after,
// so they do not depend on each other's order.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ordercontrollertest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class OrderControllerTest {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate database;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void successfulOrderSavesOrderAndItemsAndDeductsStock() throws Exception {
        int stock100G = stock("ETX-2i-100G");
        int stockPowerFlow = stock("PowerFlow-2-10G");
        int ordersBefore = orderCount();

        placeOrder("""
                {"customerName":"  Northstar Networks  ","items":[
                  {"sku":"ETX-2i-100G","quantity":2},
                  {"sku":"PowerFlow-2-10G","quantity":1}]}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.customerName").value("Northstar Networks"))
                .andExpect(jsonPath("$.items", hasSize(2)));

        assertThat(stock("ETX-2i-100G")).isEqualTo(stock100G - 2);
        assertThat(stock("PowerFlow-2-10G")).isEqualTo(stockPowerFlow - 1);
        assertThat(orderCount()).isEqualTo(ordersBefore + 1);
        Long orderId = latestOrderId();
        assertThat(database.queryForObject("select customer_name from orders where id = ?", String.class, orderId))
                .isEqualTo("Northstar Networks");
        assertThat(itemCount(orderId)).isEqualTo(2);
    }

    @Test
    void repeatedSkusAreCombinedIntoOneItem() throws Exception {
        int stockBefore = stock("MiNID");

        placeOrder("""
                {"customerName":"Example","items":[
                  {"sku":"MiNID","quantity":2},
                  {"sku":"MiNID","quantity":1}]}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].sku").value("MiNID"))
                .andExpect(jsonPath("$.items[0].quantity").value(3));

        assertThat(stock("MiNID")).isEqualTo(stockBefore - 3);
        assertThat(itemCount(latestOrderId())).isEqualTo(1);
    }

    static Stream<String> invalidOrders() {
        return Stream.of(
            "{bad json",
            "{}",
            "{\"customerName\":\"   \",\"items\":[{\"sku\":\"MiNID\",\"quantity\":1}]}",
            "{\"customerName\":\"" + "x".repeat(161) + "\",\"items\":[{\"sku\":\"MiNID\",\"quantity\":1}]}",
            "{\"customerName\":\"Example\",\"items\":[]}",
            "{\"customerName\":\"Example\",\"items\":[{\"quantity\":1}]}",
            "{\"customerName\":\"Example\",\"items\":[{\"sku\":\" \",\"quantity\":1}]}",
            "{\"customerName\":\"Example\",\"items\":[{\"sku\":\"MiNID\"}]}",
            "{\"customerName\":\"Example\",\"items\":[{\"sku\":\"MiNID\",\"quantity\":0}]}",
            "{\"customerName\":\"Example\",\"items\":[{\"sku\":\"MiNID\",\"quantity\":-1}]}",
            "{\"customerName\":\"Example\",\"items\":[{\"sku\":\"MiNID\",\"quantity\":1.5}]}",
            "{\"customerName\":\"Example\",\"items\":[{\"sku\":\"MiNID\",\"quantity\":2147483648}]}",
            "{\"customerName\":\"Example\",\"items\":[{\"sku\":\"MiNID\",\"quantity\":2147483647},"
                    + "{\"sku\":\"MiNID\",\"quantity\":1}]}");
    }

    @ParameterizedTest
    @MethodSource("invalidOrders")
    void invalidOrdersReturn400WithoutChanges(String body) throws Exception {
        int stockBefore = stock("MiNID");
        int ordersBefore = orderCount();

        placeOrder(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", not(emptyString())));

        assertThat(stock("MiNID")).isEqualTo(stockBefore);
        assertThat(orderCount()).isEqualTo(ordersBefore);
    }

    @Test
    void unknownSkuRejectsWholeOrder() throws Exception {
        int stockBefore = stock("ETX-2i-100G");
        int ordersBefore = orderCount();

        placeOrder("""
                {"customerName":"Example","items":[
                  {"sku":"ETX-2i-100G","quantity":1},
                  {"sku":"no-such-sku","quantity":1}]}
                """)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found."));

        assertThat(stock("ETX-2i-100G")).isEqualTo(stockBefore);
        assertThat(orderCount()).isEqualTo(ordersBefore);
    }

    @Test
    void insufficientStockRejectsWholeOrderAndRollsBackOtherItems() throws Exception {
        int stock100G = stock("ETX-2i-100G");
        int stock400G = stock("ETX-2i-400G");
        int ordersBefore = orderCount();

        // ETX-2i-100G sorts first, so its stock is deducted before 400G fails: this proves the rollback.
        placeOrder("""
                {"customerName":"Example","items":[
                  {"sku":"ETX-2i-100G","quantity":1},
                  {"sku":"ETX-2i-400G","quantity":%d}]}
                """.formatted(stock400G + 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Insufficient stock."));

        assertThat(stock("ETX-2i-100G")).isEqualTo(stock100G);
        assertThat(stock("ETX-2i-400G")).isEqualTo(stock400G);
        assertThat(orderCount()).isEqualTo(ordersBefore);
    }

    private ResultActions placeOrder(String body) throws Exception {
        return mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int stock(String sku) {
        return database.queryForObject("select available from inventory where sku = ?", Integer.class, sku);
    }

    private int orderCount() {
        return database.queryForObject("select count(*) from orders", Integer.class);
    }

    private Long latestOrderId() {
        return database.queryForObject("select max(id) from orders", Long.class);
    }

    private int itemCount(Long orderId) {
        return database.queryForObject("select count(*) from order_items where order_id = ?", Integer.class, orderId);
    }
}

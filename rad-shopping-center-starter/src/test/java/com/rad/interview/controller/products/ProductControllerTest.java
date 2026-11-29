package com.rad.interview.controller.products;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// Runs against the Flyway-seeded H2 database (41 products); these tests only read data.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:productcontrollertest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class ProductControllerTest {
    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void listReturnsAllProductsWithStock() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(41)))
                .andExpect(jsonPath("$[?(@.sku == 'ETX-2i-400G')].available").value(5));
    }

    @Test
    void queryMatchesIgnoringCase() throws Exception {
        mockMvc.perform(get("/api/products").param("query", "minid"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("MiNID"));
    }

    @Test
    void familyMatchesExactlyIgnoringCase() throws Exception {
        mockMvc.perform(get("/api/products").param("family", "smart sfps"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[*].family", everyItem(is("Smart SFPs"))));

        // A partial family name is not an exact match
        mockMvc.perform(get("/api/products").param("family", "smart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void queryAndFamilyApplyTogether() throws Exception {
        mockMvc.perform(get("/api/products").param("query", "minid").param("family", "Smart SFPs"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sku").value("MiNID"));

        mockMvc.perform(get("/api/products").param("query", "minid").param("family", "IoT Gateways"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void blankFiltersAreIgnored() throws Exception {
        mockMvc.perform(get("/api/products").param("query", " ").param("family", " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(41)));
    }

    @Test
    void noMatchReturnsEmptyArray() throws Exception {
        mockMvc.perform(get("/api/products").param("query", "no-such-product"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void productDetailsIncludeStock() throws Exception {
        mockMvc.perform(get("/api/products/ETX-2i-400G"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("ETX-2i-400G"))
                .andExpect(jsonPath("$.family").value("Carrier Ethernet Access Devices and Routers"))
                .andExpect(jsonPath("$.imageUrl").value("/images/etx-2i-400g.png"))
                .andExpect(jsonPath("$.available").value(5));
    }

    @Test
    void inventoryReturnsSkuAndAvailable() throws Exception {
        mockMvc.perform(get("/api/products/ETX-2i-400G/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("ETX-2i-400G"))
                .andExpect(jsonPath("$.available").value(5));
    }

    @Test
    void unknownSkuReturns404ForDetailsAndInventory() throws Exception {
        mockMvc.perform(get("/api/products/no-such-sku"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found."));

        mockMvc.perform(get("/api/products/no-such-sku/inventory"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found."));
    }
}

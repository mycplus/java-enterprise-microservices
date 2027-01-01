package com.mycplus.platform.product.persistence;

import com.mycplus.platform.product.ProductServiceApplication;
import com.mycplus.platform.product.application.CatalogAdminService;
import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.application.Page;
import com.mycplus.platform.product.application.ProductDetails;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductSort;
import com.mycplus.platform.product.application.ProductVersionConflictException;
import com.mycplus.platform.product.application.ProductWithCategory;
import com.mycplus.platform.product.application.SkuConflictException;
import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.domain.Sku;
import com.mycplus.platform.product.infrastructure.InMemoryCatalogRepository;
import com.mycplus.platform.product.support.PermissiveSecurityTestConfiguration;
import com.mycplus.platform.product.support.QueryCatalogFixture;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MariaDB tests for the Spring Data JPA adapter, transactions, versioning, paging and query counts.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PermissiveSecurityTestConfiguration.class)
@ActiveProfiles("it")
@Testcontainers(disabledWithoutDocker = false)
class CatalogPersistenceIT {

    private static final UUID DESKS = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID CHAIRS = UUID.fromString("00000000-0000-0000-0000-000000000006");

    @Container
    static final MariaDBContainer DATABASE = new MariaDBContainer("mariadb:12.3.4")
            .withDatabaseName("product_db")
            .withUsername("product_app")
            .withPassword("test-app-password")
            .withStartupTimeout(java.time.Duration.ofMinutes(3));

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CatalogAdminService adminService;

    @Autowired
    private CatalogQueryService queryService;

    @Autowired
    private CatalogRepository repository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Value("${spring.jpa.hibernate.ddl-auto}")
    private String ddlAuto;

    @Value("${spring.jpa.open-in-view}")
    private boolean openInView;

    @BeforeEach
    void cleanDatabase() {
        QueryCatalogFixture.clean(jdbc);
        statistics().clear();
    }

    @Test
    void flywaySeedsCategoriesAndHibernateValidatesTheSchema() {
        assertThat(ddlAuto).isEqualTo("validate");
        assertThat(openInView).isFalse();
        assertThat(AopUtils.isAopProxy(adminService)).isTrue();
        assertThat(jdbc.queryForList(
                "SELECT version FROM flyway_schema_history ORDER BY installed_rank", String.class))
                .containsExactly("1", "2");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM category", Integer.class)).isEqualTo(6);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product", Integer.class)).isZero();
    }

    @Test
    void mappingRoundTripsRowsAndCategoryName() {
        Instant now = Instant.parse("2026-01-15T09:30:00.123456Z");
        Product product = Product.create(
                        new Sku("MAP-001"), "Mapped Desk", Money.usd("429.00"), DESKS, now)
                .publish(now);

        repository.saveProduct(product);

        ProductWithCategory view = repository.findProductWithCategoryById(product.id()).orElseThrow();
        assertThat(view.categoryName()).isEqualTo("Desks");
        assertThat(view.product().id()).isEqualTo(product.id());
        assertThat(view.product().sku().value()).isEqualTo("MAP-001");
        assertThat(view.product().name()).isEqualTo("Mapped Desk");
        assertThat(view.product().price().amount()).isEqualByComparingTo("429.00");
        assertThat(view.product().price().amount().scale()).isEqualTo(2);
        assertThat(view.product().categoryId()).isEqualTo(DESKS);
        assertThat(view.product().status()).isEqualTo(PublicationStatus.ACTIVE);
        assertThat(view.product().createdAt()).isEqualTo(now);
        assertThat(view.product().updatedAt()).isEqualTo(now);
        assertThat(versionOf(product.id())).isZero();

        Instant later = now.plusSeconds(60);
        Product changed = view.product().withDetails(
                new Sku("MAP-001"), "Mapped Desk Renamed", Money.usd("459.00"), CHAIRS, later);
        repository.saveProduct(changed);

        ProductWithCategory reread = repository.findProductWithCategoryById(product.id()).orElseThrow();
        assertThat(reread.product().name()).isEqualTo("Mapped Desk Renamed");
        assertThat(reread.product().price().amount()).isEqualByComparingTo("459.00");
        assertThat(reread.product().categoryId()).isEqualTo(CHAIRS);
        assertThat(reread.categoryName()).isEqualTo("Chairs");
        assertThat(reread.product().createdAt()).isEqualTo(now);
        assertThat(reread.product().updatedAt()).isEqualTo(later);
        assertThat(versionOf(product.id())).isEqualTo(1L);
        assertThat(queryService.findActiveProduct(product.id())).get()
                .extracting(ProductWithCategory::categoryName)
                .isEqualTo("Chairs");
    }

    @Test
    void failedSkuChangeRollsBackEarlierWriteInTheSameTransaction() {
        ProductWithCategory first = adminService.create(
                details("ROLLBACK-01", "First Rollback", "100.00", DESKS));
        ProductWithCategory second = adminService.create(
                details("ROLLBACK-02", "Second Rollback", "200.00", DESKS));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            adminService.update(
                    first.product().id(),
                    details("ROLLBACK-01", "First Changed", "150.00", DESKS));
            adminService.update(
                    second.product().id(),
                    details("ROLLBACK-01", "Second Changed", "250.00", DESKS));
        })).isInstanceOf(SkuConflictException.class);

        ProductWithCategory firstAfter = adminService.get(first.product().id());
        ProductWithCategory secondAfter = adminService.get(second.product().id());
        assertThat(firstAfter.product().name()).isEqualTo("First Rollback");
        assertThat(firstAfter.product().price().amount()).isEqualByComparingTo("100.00");
        assertThat(secondAfter.product().name()).isEqualTo("Second Rollback");
        assertThat(secondAfter.product().sku().value()).isEqualTo("ROLLBACK-02");
        assertThat(versionOf(first.product().id())).isZero();
        assertThat(versionOf(second.product().id())).isZero();
    }

    @Test
    void staleVersionIsRejectedAndTheCommittedUpdateSurvives() {
        ProductWithCategory created = adminService.create(
                details("VERSION-01", "Version Desk", "100.00", DESKS));
        UUID id = created.product().id();
        TransactionTemplate outer = new TransactionTemplate(transactionManager);
        TransactionTemplate inner = new TransactionTemplate(transactionManager);
        inner.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> outer.executeWithoutResult(status -> {
            adminService.get(id);
            inner.executeWithoutResult(innerStatus ->
                    adminService.update(id, details("VERSION-01", "First Writer", "110.00", DESKS)));
            adminService.update(id, details("VERSION-01", "Second Writer", "120.00", DESKS));
        })).isInstanceOf(ProductVersionConflictException.class);

        ProductWithCategory after = adminService.get(id);
        assertThat(after.product().name()).isEqualTo("First Writer");
        assertThat(after.product().price().amount()).isEqualByComparingTo("110.00");
        assertThat(versionOf(id)).isEqualTo(1L);
    }

    @Test
    void listIsPagedSearchedAndFilteredInTheDatabase() {
        QueryCatalogFixture.insert(jdbc);
        ProductWithCategory draft = adminService.create(
                details("DRAFT-001", "Draft Query Product", "50.00", CHAIRS));
        ProductWithCategory archived = adminService.create(
                details("ARCH-001", "Archived Query Product", "60.00", CHAIRS));
        adminService.publish(archived.product().id());
        adminService.archive(archived.product().id());

        Page<ProductWithCategory> middle = queryService.search(
                new ProductQuery(null, null, ProductSort.NAME_ASC, 1, 4));
        assertThat(names(middle)).containsExactly(
                "Query Product 05", "Query Product 06", "Query Product 07", "Query Product 08");
        assertThat(middle.totalElements()).isEqualTo(12);
        assertThat(middle.totalPages()).isEqualTo(3);
        assertThat(middle.page()).isEqualTo(1);
        assertThat(middle.size()).isEqualTo(4);

        Page<ProductWithCategory> first = queryService.search(
                new ProductQuery(null, null, ProductSort.NAME_ASC, 0, 2));
        Page<ProductWithCategory> beyond = queryService.search(
                new ProductQuery(null, null, ProductSort.NAME_ASC, 6, 2));
        assertThat(names(first)).containsExactly("Query Product 01", "Query Product 02");
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(12);

        assertThat(names(queryService.search(
                new ProductQuery(null, null, ProductSort.NAME_DESC, 0, 12))))
                .containsExactly(
                        "Query Product 12", "Query Product 11", "Query Product 10",
                        "Query Product 09", "Query Product 08", "Query Product 07",
                        "Query Product 06", "Query Product 05", "Query Product 04",
                        "Query Product 03", "Query Product 02", "Query Product 01");
        assertThat(names(queryService.search(
                new ProductQuery(null, null, ProductSort.PRICE_ASC, 0, 12))))
                .containsExactly(
                        "Query Product 12", "Query Product 11", "Query Product 10",
                        "Query Product 09", "Query Product 08", "Query Product 07",
                        "Query Product 06", "Query Product 05", "Query Product 04",
                        "Query Product 03", "Query Product 02", "Query Product 01");
        assertThat(names(queryService.search(
                new ProductQuery(null, null, ProductSort.PRICE_DESC, 0, 12))))
                .containsExactly(
                        "Query Product 01", "Query Product 02", "Query Product 03",
                        "Query Product 04", "Query Product 05", "Query Product 06",
                        "Query Product 07", "Query Product 08", "Query Product 09",
                        "Query Product 10", "Query Product 11", "Query Product 12");

        Page<ProductWithCategory> root = queryService.search(
                new ProductQuery(null, QueryCatalogFixture.ROOT_ID, ProductSort.NAME_ASC, 1, 2));
        assertThat(names(root)).containsExactly("Query Product 03", "Query Product 04");
        assertThat(root.totalElements()).isEqualTo(12);
        Page<ProductWithCategory> child = queryService.search(
                new ProductQuery(null, QueryCatalogFixture.categoryId(5), ProductSort.NAME_ASC, 0, 20));
        assertThat(names(child)).containsExactly("Query Product 05");
        Page<ProductWithCategory> unknown = queryService.search(
                new ProductQuery(null, UUID.randomUUID(), ProductSort.NAME_ASC, 0, 20));
        assertThat(unknown.content()).isEmpty();
        assertThat(unknown.totalElements()).isZero();

        assertThat(names(queryService.search(
                new ProductQuery("product 03", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Query Product 03");
        assertThat(names(queryService.search(
                new ProductQuery("QRY-004", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Query Product 04");
        assertThat(queryService.search(
                new ProductQuery("zzz", null, ProductSort.NAME_ASC, 0, 20)).content()).isEmpty();

        assertThat(queryService.findActiveProduct(draft.product().id())).isEmpty();
        assertThat(queryService.findActiveProduct(archived.product().id())).isEmpty();
    }

    @Test
    void aPageFarBeyondTheEndIsEmpty() throws Exception {
        createActive("FAR-001", "Far Desk", "10.00", DESKS);

        mockMvc.perform(get("/api/v1/products").param("page", "2147483647").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page").value(2147483647))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void updatesAtTheSameMomentNeverOverwriteEachOther() throws Exception {
        UUID id = adminService.create(details("SAME-01", "Shared Desk", "100.00", DESKS)).product().id();
        int writers = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> answers = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(writers)) {
            for (int writer = 0; writer < writers; writer++) {
                String body = """
                        {"sku":"SAME-01","name":"Writer %d","price":"100.00","categoryId":"%s"}
                        """.formatted(writer, DESKS);
                answers.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(put("/api/v1/admin/products/" + id)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        long saved = 0;
        for (Future<Integer> answer : answers) {
            assertThat(answer.get()).isIn(200, 409);
            if (answer.get() == 200) {
                saved++;
            }
        }
        assertThat(saved).isPositive();
        assertThat(versionOf(id)).isEqualTo(saved);
    }

    @Test
    void searchTreatsPercentAndUnderscoreAsText() {
        createActive("PCT-001", "100% Desk", "10.00", DESKS);
        createActive("PCT-002", "1000 Desk", "20.00", DESKS);
        createActive("UND-001", "Desk_Mat", "30.00", DESKS);
        createActive("UND-002", "DeskXMat", "40.00", DESKS);

        assertThat(names(queryService.search(
                new ProductQuery("%", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("100% Desk");
        assertThat(names(queryService.search(
                new ProductQuery("_", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Desk_Mat");
        assertThat(names(queryService.search(
                new ProductQuery("pct-001", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("100% Desk");
        assertThat(names(queryService.search(
                new ProductQuery("  DESK ", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactlyInAnyOrder("100% Desk", "1000 Desk", "DeskXMat", "Desk_Mat");
    }

    @Test
    void searchMatchesAnAccentedNameIgnoringCase() {
        createActive("ACC-001", "Éclair Desk", "55.00", DESKS);

        assertThat(names(queryService.search(
                new ProductQuery("écl", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Éclair Desk");
        assertThat(names(queryService.search(
                new ProductQuery("ÉCLAIR", null, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Éclair Desk");
        assertThat(names(queryService.search(
                new ProductQuery("écl", DESKS, ProductSort.NAME_ASC, 0, 20))))
                .containsExactly("Éclair Desk");
    }

    @Test
    void queryCountStaysFixedForBothPageSizesAndWithACategoryFilter() throws Exception {
        QueryCatalogFixture.insert(jdbc);
        Measurement withoutFilterTwo = list(null, 1, 2);
        Measurement withoutFilterFour = list(null, 1, 4);
        Measurement withFilterTwo = list(QueryCatalogFixture.ROOT_ID, 1, 2);
        Measurement withFilterFour = list(QueryCatalogFixture.ROOT_ID, 1, 4);

        assertThat(withoutFilterTwo.statements()).isEqualTo(2);
        assertThat(withoutFilterFour.statements()).isEqualTo(2);
        assertThat(withFilterTwo.statements()).isEqualTo(3);
        assertThat(withFilterFour.statements()).isEqualTo(3);
        assertThat(withoutFilterTwo.queries())
                .anyMatch(query -> query.contains("join fetch p.category"));
        assertThat(withoutFilterTwo.queries())
                .anyMatch(query -> query.contains("select count(p)"));
        assertThat(withFilterTwo.queries())
                .anyMatch(query -> query.contains("from category"));
        assertThat(withoutFilterTwo.body()).contains("\"totalElements\":12");
        assertThat(withoutFilterTwo.body()).contains("\"categoryName\":\"Query Category 03\"");
        assertThat(withoutFilterFour.body()).contains("\"categoryName\":\"Query Category 05\"");
        assertThat(withFilterTwo.body()).contains("\"totalElements\":12");
        assertThat(withoutFilterTwo.queries()).isNotEmpty();
        System.out.println("NO_FILTER size=2 statements=" + withoutFilterTwo.statements()
                + " queries=" + withoutFilterTwo.queries());
        System.out.println("NO_FILTER size=4 statements=" + withoutFilterFour.statements()
                + " queries=" + withoutFilterFour.queries());
        System.out.println("WITH_FILTER size=2 statements=" + withFilterTwo.statements()
                + " queries=" + withFilterTwo.queries());
        System.out.println("WITH_FILTER size=4 statements=" + withFilterFour.statements()
                + " queries=" + withFilterFour.queries());
    }

    @Test
    void duplicateSkuThroughTheApiIsAConflictAndKeepsTheStoredProduct() throws Exception {
        ProductWithCategory created = adminService.create(
                details("API-DUP-01", "API Duplicate Desk", "125.00", DESKS));
        String body = """
                {"sku":"API-DUP-01","name":"Second API Desk","price":"99.00",
                 "categoryId":"%s"}
                """.formatted(DESKS);

        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SKU_CONFLICT"));

        ProductWithCategory after = adminService.get(created.product().id());
        assertThat(after.product().name()).isEqualTo("API Duplicate Desk");
        assertThat(after.product().sku().value()).isEqualTo("API-DUP-01");
        assertThat(versionOf(created.product().id())).isZero();
    }

    @Test
    void productIsReadableFromANewApplicationContext() {
        ProductWithCategory created = adminService.create(
                details("RESTART-01", "Restart Desk", "199.00", DESKS));
        UUID id = created.product().id();

        ConfigurableApplicationContext restarted = null;
        try {
            restarted = new SpringApplicationBuilder(ProductServiceApplication.class)
                    .profiles("it")
                    .web(WebApplicationType.NONE)
                    .run(
                            "--spring.datasource.url=" + DATABASE.getJdbcUrl(),
                            "--spring.datasource.username=" + DATABASE.getUsername(),
                            "--spring.datasource.password=" + DATABASE.getPassword(),
                            "--spring.jpa.hibernate.ddl-auto=validate",
                            "--spring.flyway.enabled=true");
            ProductWithCategory read = restarted.getBean(CatalogAdminService.class).get(id);
            assertThat(read.product().name()).isEqualTo("Restart Desk");
            assertThat(read.product().sku().value()).isEqualTo("RESTART-01");
            assertThat(read.categoryName()).isEqualTo("Desks");
        } finally {
            if (restarted != null) {
                restarted.close();
            }
        }
    }

    @Test
    void nameOrderCanDifferBetweenJavaAndMariaDb() {
        List<String> names = List.of(
                "apple", "Banana", "Éclair", "Zebra", "10 Desk", "2 Desk", "Desk-Mat", "Desk Mat");
        for (int index = 0; index < names.size(); index++) {
            createActive(
                    String.format("NAME-%02d", index + 1),
                    names.get(index),
                    String.format("%d.00", 10 + index),
                    DESKS);
        }
        CatalogQueryService inMemory = inMemoryService(repository.findAllCategories(), repository.findAllProducts());
        ProductQuery query = new ProductQuery(null, null, ProductSort.NAME_ASC, 0, 20);
        List<String> javaOrder = names(inMemory.search(query));
        List<String> mariaDbOrder = names(queryService.search(query));
        System.out.println("JAVA_NAME_ORDER=" + javaOrder);
        System.out.println("MARIADB_NAME_ORDER=" + mariaDbOrder);

        assertThat(javaOrder).containsExactly(
                "10 Desk", "2 Desk", "apple", "Banana", "Desk Mat", "Desk-Mat", "Zebra", "Éclair");
        assertThat(mariaDbOrder).containsExactly(
                "10 Desk", "2 Desk", "apple", "Banana", "Desk Mat", "Desk-Mat", "Éclair", "Zebra");
        assertThat(mariaDbOrder).isNotEqualTo(javaOrder);
    }

    @Test
    void idOrderCanDifferBetweenJavaAndMariaDbForATie() {
        UUID high = UUID.fromString("80000000-0000-0000-0000-000000000001");
        UUID low = UUID.fromString("10000000-0000-0000-0000-000000000002");
        Instant now = Instant.parse("2026-01-15T09:30:00Z");
        Product highProduct = Product.reconstitute(
                high, new Sku("TIE-001"), "Tie Desk", Money.usd("10.00"),
                DESKS, PublicationStatus.ACTIVE, now, now);
        Product lowProduct = Product.reconstitute(
                low, new Sku("TIE-002"), "Tie Desk", Money.usd("10.00"),
                DESKS, PublicationStatus.ACTIVE, now, now);
        repository.saveProduct(highProduct);
        repository.saveProduct(lowProduct);

        ProductQuery query = new ProductQuery(null, null, ProductSort.NAME_ASC, 0, 20);
        List<UUID> javaIds = inMemoryService(repository.findAllCategories(), List.of(highProduct, lowProduct))
                .search(query).content().stream().map(view -> view.product().id()).toList();
        List<UUID> mariaDbIds = queryService.search(query).content().stream()
                .map(view -> view.product().id()).toList();
        System.out.println("JAVA_ID_ORDER=" + javaIds);
        System.out.println("MARIADB_ID_ORDER=" + mariaDbIds);

        assertThat(javaIds).containsExactly(high, low);
        assertThat(mariaDbIds).containsExactly(low, high);
        assertThat(mariaDbIds).isNotEqualTo(javaIds);
    }

    private static CatalogQueryService inMemoryService(List<Category> categories, List<Product> products) {
        return new CatalogQueryService(new InMemoryCatalogRepository(categories, products));
    }

    private ProductWithCategory createActive(String sku, String name, String price, UUID categoryId) {
        ProductWithCategory draft = adminService.create(details(sku, name, price, categoryId));
        return adminService.publish(draft.product().id());
    }

    private Measurement list(UUID categoryId, int page, int size) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/v1/products")
                .param("page", String.valueOf(page))
                .param("size", String.valueOf(size));
        if (categoryId != null) {
            request.param("categoryId", categoryId.toString());
        }
        statistics().clear();
        MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        int statements = (int) statistics().getPrepareStatementCount();
        List<String> queries = Arrays.asList(statistics().getQueries());
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return new Measurement(statements, queries, body);
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    private Long versionOf(UUID id) {
        return jdbc.queryForObject(
                "SELECT version FROM product WHERE id = ?", Long.class, id.toString());
    }

    private static ProductDetails details(String sku, String name, String price, UUID categoryId) {
        return new ProductDetails(new Sku(sku), name, Money.usd(price), categoryId);
    }

    private static List<String> names(Page<ProductWithCategory> page) {
        return page.content().stream().map(view -> view.product().name()).toList();
    }

    private record Measurement(int statements, List<String> queries, String body) {
    }
}

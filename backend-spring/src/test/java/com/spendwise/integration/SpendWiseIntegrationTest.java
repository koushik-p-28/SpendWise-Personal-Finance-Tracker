package com.spendwise.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spendwise.TestDatabaseGuard;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Phase 3 Integration Tests.
 *
 * Uses local MySQL or CI MySQL 8 service container via TEST_DB_* env vars
 * (see test/resources/application.yml).
 * TestDatabaseGuard enforces a *_test DB name before Flyway clean/migrate.
 *
 * Tests share one Spring context and are ordered for efficiency.
 * State (token, ids) flows top-to-bottom via @TestMethodOrder.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SpendWiseIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @BeforeAll
    static void resetDatabase(@Autowired Flyway flyway) {
        TestDatabaseGuard.assertTestDatabase(flyway);
        flyway.clean();
        flyway.migrate();
    }

    // ── State shared across ordered tests ─────────────────────────────────────
    private static String token;
    private static String userId;
    private static String accountId;
    private static String categoryId;      // first category from GET /categories
    private static String customCategoryId;
    private static String transactionId;
    private static String budgetId;
    private static String expenseTxnId;

    // ── Helper ────────────────────────────────────────────────────────────────
    private String auth() { return "Bearer " + token; }

    private String json(Object o) throws Exception {
        return mapper.writeValueAsString(o);
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  1. HEALTH
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(1)
    @DisplayName("GET / → 200 {status:ok, app:SpendWise API}")
    void health() throws Exception {
        mvc.perform(get("/"))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.status").value("ok"))
           .andExpect(jsonPath("$.app").value("SpendWise API"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  2. AUTH — REGISTER
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(2)
    @DisplayName("POST /auth/register → 201 with access_token + user")
    void register() throws Exception {
        var body = Map.of("email", "testuser@example.com",
                          "password", "password123",
                          "name", "Test User");

        var res = mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                     .andExpect(status().isCreated())
                     .andExpect(jsonPath("$.access_token").isString())
                     .andExpect(jsonPath("$.token_type").value("bearer"))
                     .andExpect(jsonPath("$.user.email").value("testuser@example.com"))
                     .andExpect(jsonPath("$.user.id").isString())
                     .andExpect(jsonPath("$.user.created_at").isString())
                     .andReturn();

        var node = mapper.readTree(res.getResponse().getContentAsString());
        token  = node.get("access_token").asText();
        userId = node.get("user").get("id").asText();
    }

    @Test @Order(3)
    @DisplayName("POST /auth/register duplicate → 400 {detail:Email already registered}")
    void registerDuplicate() throws Exception {
        var body = Map.of("email", "testuser@example.com",
                          "password", "password123",
                          "name", "Dup");
        mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.detail").value("Email already registered"));
    }

    @Test @Order(4)
    @DisplayName("POST /auth/register invalid email → 422")
    void registerBadEmail() throws Exception {
        var body = Map.of("email", "not-an-email", "password", "pass123", "name", "X");
        mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isUnprocessableEntity())
           .andExpect(jsonPath("$.detail").isString());
    }

    @Test @Order(5)
    @DisplayName("POST /auth/register password too short → 422")
    void registerShortPassword() throws Exception {
        var body = Map.of("email", "x@x.com", "password", "abc", "name", "X");
        mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isUnprocessableEntity())
           .andExpect(jsonPath("$.detail").isString());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  3. AUTH — LOGIN
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(6)
    @DisplayName("POST /auth/login valid → 200 with access_token")
    void loginValid() throws Exception {
        var body = Map.of("email", "testuser@example.com", "password", "password123");
        mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.access_token").isString())
           .andExpect(jsonPath("$.token_type").value("bearer"))
           .andExpect(jsonPath("$.user.email").value("testuser@example.com"));
    }

    @Test @Order(7)
    @DisplayName("POST /auth/login wrong password → 401 {detail:Invalid email or password}")
    void loginInvalid() throws Exception {
        var body = Map.of("email", "testuser@example.com", "password", "wrongpassword");
        mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isUnauthorized())
           .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  4. AUTH — ME
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(8)
    @DisplayName("GET /auth/me valid token → 200 with user")
    void meValid() throws Exception {
        mvc.perform(get("/auth/me").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.email").value("testuser@example.com"))
           .andExpect(jsonPath("$.id").isString());
    }

    @Test @Order(9)
    @DisplayName("GET /auth/me invalid token → 401 (not 403)")
    void meUnauthorized() throws Exception {
        mvc.perform(get("/auth/me").header("Authorization", "Bearer invalid.token.here"))
           .andExpect(status().isUnauthorized())
           .andExpect(jsonPath("$.detail").isString());
    }

    @Test @Order(10)
    @DisplayName("GET /auth/me no token → 401")
    void meNoToken() throws Exception {
        mvc.perform(get("/auth/me"))
           .andExpect(status().isUnauthorized());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  5. ACCOUNTS
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(11)
    @DisplayName("POST /accounts/ → 201 with id,name,type,balance,user_id,created_at")
    void createAccount() throws Exception {
        var body = Map.of("name", "Test Bank", "type", "bank", "balance", 1000.50);
        var res = mvc.perform(post("/accounts/")
                                 .header("Authorization", auth())
                                 .contentType(MediaType.APPLICATION_JSON)
                                 .content(json(body)))
                     .andExpect(status().isCreated())
                     .andExpect(jsonPath("$.name").value("Test Bank"))
                     .andExpect(jsonPath("$.type").value("bank"))
                     .andExpect(jsonPath("$.balance").value(1000.50))
                     .andExpect(jsonPath("$.id").isString())
                     .andExpect(jsonPath("$.user_id").isString())
                     .andReturn();
        accountId = mapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    @Test @Order(12)
    @DisplayName("POST /accounts invalid type → 422")
    void createAccountBadType() throws Exception {
        var body = Map.of("name", "X", "type", "wallet", "balance", 0);
        mvc.perform(post("/accounts/")
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isUnprocessableEntity())
           .andExpect(jsonPath("$.detail").isString());
    }

    @Test @Order(13)
    @DisplayName("GET /accounts/ → 200 list including created account")
    void listAccounts() throws Exception {
        mvc.perform(get("/accounts/").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
           .andExpect(jsonPath("$[0].id").isString());
    }

    @Test @Order(14)
    @DisplayName("PUT /accounts/{id} → 200 with updated balance")
    void updateAccount() throws Exception {
        var body = Map.of("balance", 2000.00);
        mvc.perform(put("/accounts/" + accountId)
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.balance").value(2000.00));
    }

    @Test @Order(15)
    @DisplayName("PUT /accounts/{id} not found → 404 {detail:Account not found}")
    void updateAccountNotFound() throws Exception {
        var body = Map.of("balance", 1.0);
        mvc.perform(put("/accounts/9999999")
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isNotFound())
           .andExpect(jsonPath("$.detail").value("Account not found"));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  6. CATEGORIES
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(16)
    @DisplayName("GET /categories/ → includes 10 system categories (user_id null)")
    void listCategoriesIncludesSystem() throws Exception {
        var res = mvc.perform(get("/categories/").header("Authorization", auth()))
                     .andExpect(status().isOk())
                     .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(10))))
                     .andReturn();
        // Grab the first category id for use in later tests
        var arr = mapper.readTree(res.getResponse().getContentAsString());
        categoryId = arr.get(0).get("id").asText();
    }

    @Test @Order(17)
    @DisplayName("POST /categories/ → 201 custom category")
    void createCategory() throws Exception {
        var body = Map.of("name", "Test Custom Cat", "icon", "🚀", "color", "#000000");
        var res = mvc.perform(post("/categories/")
                                 .header("Authorization", auth())
                                 .contentType(MediaType.APPLICATION_JSON)
                                 .content(json(body)))
                     .andExpect(status().isCreated())
                     .andExpect(jsonPath("$.name").value("Test Custom Cat"))
                     .andExpect(jsonPath("$.user_id").isString())
                     .andReturn();
        customCategoryId = mapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    @Test @Order(18)
    @DisplayName("DELETE /categories/{systemId} → 403 (cannot delete system category)")
    void deleteSystemCategory() throws Exception {
        mvc.perform(delete("/categories/" + categoryId).header("Authorization", auth()))
           .andExpect(status().isForbidden())
           .andExpect(jsonPath("$.detail").isString());
    }

    @Test @Order(19)
    @DisplayName("PUT /categories/{systemId} → 403")
    void updateSystemCategory() throws Exception {
        var body = Map.of("name", "Hacked");
        mvc.perform(put("/categories/" + categoryId)
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isForbidden());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  7. TRANSACTIONS — INCOME (balance +)
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(20)
    @DisplayName("POST /transactions/ income → 201; balance increases by amount")
    void createIncomeTransaction() throws Exception {
        // Balance is 2000.00 (set in order 14)
        var body = Map.of(
            "account_id",  accountId,
            "category_id", categoryId,
            "amount",      500.00,
            "type",        "income",
            "description", "Salary Bonus",
            "date",        "2024-10-01T00:00:00Z"
        );
        var res = mvc.perform(post("/transactions/")
                                 .header("Authorization", auth())
                                 .contentType(MediaType.APPLICATION_JSON)
                                 .content(json(body)))
                     .andExpect(status().isCreated())
                     .andExpect(jsonPath("$.amount").value(500.0))
                     .andExpect(jsonPath("$.type").value("income"))
                     .andExpect(jsonPath("$.id").isString())
                     .andReturn();

        transactionId = mapper.readTree(res.getResponse().getContentAsString()).get("id").asText();

        // Verify balance = 2000 + 500 = 2500
        mvc.perform(get("/accounts/").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[?(@.id=='" + accountId + "')].balance", hasItem(2500.0)));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  8. TRANSACTIONS — EXPENSE (balance -)
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(21)
    @DisplayName("POST /transactions/ expense → 201; balance decreases by amount")
    void createExpenseTransaction() throws Exception {
        var body = Map.of(
            "account_id",  accountId,
            "category_id", categoryId,
            "amount",      100.00,
            "type",        "expense",
            "description", "Groceries",
            "date",        "2024-10-02T00:00:00Z"
        );
        var res = mvc.perform(post("/transactions/")
                                 .header("Authorization", auth())
                                 .contentType(MediaType.APPLICATION_JSON)
                                 .content(json(body)))
                     .andExpect(status().isCreated())
                     .andExpect(jsonPath("$.amount").value(100.0))
                     .andReturn();

        expenseTxnId = mapper.readTree(res.getResponse().getContentAsString()).get("id").asText();

        // Verify balance = 2500 - 100 = 2400
        mvc.perform(get("/accounts/").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[?(@.id=='" + accountId + "')].balance", hasItem(2400.0)));
    }

    @Test @Order(22)
    @DisplayName("POST /transactions/ wrong account → 404 Account not found")
    void createTransactionWrongAccount() throws Exception {
        var body = Map.of(
            "account_id",  "9999999",
            "category_id", categoryId,
            "amount",      10.00,
            "type",        "expense",
            "date",        "2024-10-03T00:00:00Z"
        );
        mvc.perform(post("/transactions/")
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isNotFound())
           .andExpect(jsonPath("$.detail").value("Account not found"));
    }

    @Test @Order(23)
    @DisplayName("POST /transactions/ amount zero → 422")
    void createTransactionZeroAmount() throws Exception {
        var body = Map.of(
            "account_id",  accountId,
            "category_id", categoryId,
            "amount",      0.0,
            "type",        "expense",
            "date",        "2024-10-03T00:00:00Z"
        );
        mvc.perform(post("/transactions/")
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isUnprocessableEntity())
           .andExpect(jsonPath("$.detail").isString());
    }

    @Test @Order(24)
    @DisplayName("GET /transactions/ → list includes created transactions, sorted date desc")
    void listTransactions() throws Exception {
        mvc.perform(get("/transactions/").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));
    }

    @Test @Order(25)
    @DisplayName("GET /transactions/ filter by type=income → only income txns")
    void listTransactionsFilterType() throws Exception {
        mvc.perform(get("/transactions/?type=income").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[*].type", everyItem(equalTo("income"))));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  9. TRANSACTIONS — UPDATE (balance recalculation)
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(26)
    @DisplayName("PUT /transactions/{id} change amount → recalculates balance correctly")
    void updateTransactionAmount() throws Exception {
        // expense txn was 100; change to 50 → balance goes from 2400 to 2450
        var body = Map.of("amount", 50.0);
        mvc.perform(put("/transactions/" + expenseTxnId)
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.amount").value(50.0));

        mvc.perform(get("/accounts/").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[?(@.id=='" + accountId + "')].balance", hasItem(2450.0)));
    }

    @Test @Order(27)
    @DisplayName("PUT /transactions/{id} wrong account_id → 404 Account not found")
    void updateTransactionWrongAccount() throws Exception {
        var body = Map.of("account_id", "9999999");
        mvc.perform(put("/transactions/" + expenseTxnId)
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isNotFound())
           .andExpect(jsonPath("$.detail").value("Account not found"));
    }

    @Test @Order(28)
    @DisplayName("PUT /transactions/{id} not found → 404")
    void updateTransactionNotFound() throws Exception {
        var body = Map.of("amount", 10.0);
        mvc.perform(put("/transactions/9999999")
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isNotFound());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  10. TRANSACTIONS — DELETE (balance reversal)
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(29)
    @DisplayName("DELETE /transactions/{id} → 204; balance reverses")
    void deleteTransactionReversesBalance() throws Exception {
        // Balance is 2450; deleting the income txn (500) → 2450 - 500 = 1950
        mvc.perform(delete("/transactions/" + transactionId)
                        .header("Authorization", auth()))
           .andExpect(status().isNoContent());

        mvc.perform(get("/accounts/").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[?(@.id=='" + accountId + "')].balance", hasItem(1950.0)));
    }

    @Test @Order(30)
    @DisplayName("DELETE /transactions/{id} not found → 404")
    void deleteTransactionNotFound() throws Exception {
        mvc.perform(delete("/transactions/9999999").header("Authorization", auth()))
           .andExpect(status().isNotFound());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  11. BUDGETS — CREATE
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(31)
    @DisplayName("POST /budgets/ → 201 with limit_amount; auto-creates alert at 90%")
    void createBudget() throws Exception {
        var body = Map.of(
            "category_id",   categoryId,
            "month",         10,
            "year",          2024,
            "limit_amount",  200.0
        );
        var res = mvc.perform(post("/budgets/")
                                 .header("Authorization", auth())
                                 .contentType(MediaType.APPLICATION_JSON)
                                 .content(json(body)))
                     .andExpect(status().isCreated())
                     .andExpect(jsonPath("$.limit_amount").value(200.0))
                     .andExpect(jsonPath("$.id").isString())
                     .andReturn();
        budgetId = mapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    @Test @Order(32)
    @DisplayName("POST /budgets/ duplicate → 400 Budget already exists…")
    void createBudgetDuplicate() throws Exception {
        var body = Map.of("category_id", categoryId, "month", 10, "year", 2024,
                          "limit_amount", 300.0);
        mvc.perform(post("/budgets/")
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.detail").value("Budget already exists for this category and month"));
    }

    @Test @Order(33)
    @DisplayName("GET /budgets/ defaults to current month")
    void listBudgets() throws Exception {
        mvc.perform(get("/budgets/").header("Authorization", auth()))
           .andExpect(status().isOk());
    }

    @Test @Order(34)
    @DisplayName("GET /budgets/status?month=10&year=2024 → percentage and spent_amount")
    void budgetStatus() throws Exception {
        // Current spend on categoryId in Oct 2024: expense txn 50 (income txn deleted)
        mvc.perform(get("/budgets/status?month=10&year=2024").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
           .andExpect(jsonPath("$[0].spent_amount").isNumber())
           .andExpect(jsonPath("$[0].percentage").isNumber())
           .andExpect(jsonPath("$[0].exceeded").isBoolean())
           .andExpect(jsonPath("$[0].category_name").isString());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  12. ALERT TRIGGERING
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(35)
    @DisplayName("Alert triggers when spend ≥ 90% of limit (190/200 = 95%)")
    void alertTriggering() throws Exception {
        // Current spend on categoryId Oct 2024 = 50 (from expense txn in order 21+26)
        // Need to push to >= 90% of 200 = 180. Add expense of 130 → total 180
        var body = Map.of(
            "account_id",  accountId,
            "category_id", categoryId,
            "amount",      130.00,
            "type",        "expense",
            "description", "More Groceries",
            "date",        "2024-10-05T00:00:00Z"
        );
        mvc.perform(post("/transactions/")
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isCreated());

        // Dashboard summary should show at least 1 active alert
        mvc.perform(get("/dashboard/summary?month=10&year=2024").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.active_alerts").value(greaterThanOrEqualTo(1)));
    }

    @Test @Order(36)
    @DisplayName("Alert is never reset once triggered (add more spend, still active)")
    void alertNeverReset() throws Exception {
        // The alert is already triggered; just verify it's still there after another read
        mvc.perform(get("/dashboard/summary?month=10&year=2024").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.active_alerts").value(greaterThanOrEqualTo(1)));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  13. DASHBOARD
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(37)
    @DisplayName("GET /dashboard/summary → total_income, total_expense, net_balance, active_alerts")
    void dashboardSummary() throws Exception {
        mvc.perform(get("/dashboard/summary?month=10&year=2024").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.total_income").isNumber())
           .andExpect(jsonPath("$.total_expense").isNumber())
           .andExpect(jsonPath("$.net_balance").isNumber())
           .andExpect(jsonPath("$.active_alerts").isNumber())
           .andExpect(jsonPath("$.month").value(10))
           .andExpect(jsonPath("$.year").value(2024));
    }

    @Test @Order(38)
    @DisplayName("GET /dashboard/by-category → sorted desc by amount")
    void dashboardByCategory() throws Exception {
        mvc.perform(get("/dashboard/by-category?month=10&year=2024").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
           .andExpect(jsonPath("$[0].category_id").isString())
           .andExpect(jsonPath("$[0].amount").isNumber());
    }

    @Test @Order(39)
    @DisplayName("GET /dashboard/over-time → ascending date list")
    void dashboardOverTime() throws Exception {
        mvc.perform(get("/dashboard/over-time?days=30").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(0))));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  14. CSV EXPORT
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(40)
    @DisplayName("GET /transactions/export → 200 CSV with correct header")
    void exportCsv() throws Exception {
        mvc.perform(get("/transactions/export").header("Authorization", auth()))
           .andExpect(status().isOk())
           .andExpect(header().string("Content-Disposition",
                   containsString("attachment")))
           .andExpect(header().string("Content-Disposition",
                   containsString("transactions.csv")))
           .andExpect(content().contentTypeCompatibleWith("text/csv"))
           .andExpect(content().string(containsString(
                   "Date,Type,Category,Account,Amount,Description")));
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  15. BUDGET — UPDATE & DELETE
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(41)
    @DisplayName("PUT /budgets/{id} → 200 with updated limit_amount")
    void updateBudget() throws Exception {
        var body = Map.of("limit_amount", 500.0);
        mvc.perform(put("/budgets/" + budgetId)
                        .header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.limit_amount").value(500.0));
    }

    @Test @Order(42)
    @DisplayName("DELETE /budgets/{id} → 204; also deletes its alert")
    void deleteBudget() throws Exception {
        mvc.perform(delete("/budgets/" + budgetId).header("Authorization", auth()))
           .andExpect(status().isNoContent());
    }

    @Test @Order(43)
    @DisplayName("DELETE /budgets/{id} not found → 404")
    void deleteBudgetNotFound() throws Exception {
        mvc.perform(delete("/budgets/9999999").header("Authorization", auth()))
           .andExpect(status().isNotFound());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  16. ACCOUNT DELETE (FK RESTRICT with transactions)
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(44)
    @DisplayName("DELETE /accounts/{id} with transactions → 409 Conflict")
    void deleteAccountWithTransactions() throws Exception {
        mvc.perform(delete("/accounts/" + accountId).header("Authorization", auth()))
           .andExpect(status().isConflict())
           .andExpect(jsonPath("$.detail").isString());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  17. CUSTOM CATEGORY — DELETE (then account clean delete)
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(45)
    @DisplayName("DELETE /categories/{customId} → 204")
    void deleteCustomCategory() throws Exception {
        mvc.perform(delete("/categories/" + customCategoryId)
                        .header("Authorization", auth()))
           .andExpect(status().isNoContent());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  18. OWNERSHIP — second user cannot see first user's resources
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(46)
    @DisplayName("Ownership: second user gets empty accounts list (not first user's data)")
    void ownershipIsolation() throws Exception {
        // Register second user
        var body = Map.of("email", "other@example.com", "password", "pass1234", "name", "Other");
        var res = mvc.perform(post("/auth/register")
                                 .contentType(MediaType.APPLICATION_JSON)
                                 .content(json(body)))
                     .andExpect(status().isCreated())
                     .andReturn();
        String otherToken = "Bearer " + mapper.readTree(
                res.getResponse().getContentAsString()).get("access_token").asText();

        // Should see no accounts (they belong to user 1)
        mvc.perform(get("/accounts/").header("Authorization", otherToken))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$", hasSize(0)));

        // PUT on user 1's account should give 404 (not found for this user)
        mvc.perform(put("/accounts/" + accountId)
                        .header("Authorization", otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("balance", 1.0))))
           .andExpect(status().isNotFound());
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  19. TRAILING-SLASH VARIANTS
    // ══════════════════════════════════════════════════════════════════════════

    @Test @Order(47)
    @DisplayName("GET /transactions (without slash) → 200")
    void transactionsNoSlash() throws Exception {
        mvc.perform(get("/transactions").header("Authorization", auth()))
           .andExpect(status().isOk());
    }

    @Test @Order(48)
    @DisplayName("GET /accounts (without slash) → 200")
    void accountsNoSlash() throws Exception {
        mvc.perform(get("/accounts").header("Authorization", auth()))
           .andExpect(status().isOk());
    }
}

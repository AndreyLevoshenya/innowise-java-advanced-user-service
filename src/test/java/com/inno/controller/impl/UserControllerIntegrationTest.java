package com.inno.controller.impl;

import com.inno.repository.PaymentCardRepository;
import com.inno.repository.UserRepository;
import com.inno.repository.model.PaymentCard;
import com.inno.repository.model.User;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.inno.controller.RestConstants.USERS_V1_API_PATH;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserControllerIntegrationTest extends AbstractIntegrationTest {

    private static final String BY_ID = USERS_V1_API_PATH + "/{id}";
    private static final String STATUS = USERS_V1_API_PATH + "/{id}/status";
    private static final String CARDS = USERS_V1_API_PATH + "/{id}/cards";
    private static final String BY_EMAIL = USERS_V1_API_PATH + "/email/{email}";
    private static final String NOT_EXISTING_EMAIL = "invalid@gmail.com";
    private static final UUID NOT_EXISTING_ID = UUID.fromString("111a1111-a11a-11a1-a111-111111111111");

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentCardRepository paymentCardRepository;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        paymentCardRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ---------- helpers ----------

    private Map<String, Object> userBody(String id, String name, String surname, String email) {
        Map<String, Object> body = new HashMap<>();
        body.put("id", id);
        body.put("name", name);
        body.put("surname", surname);
        body.put("birthDate", "1998-05-20");
        body.put("email", email);
        body.put("active", true);
        return body;
    }

    private UUID createUserViaApi(String id, String name, String surname, String email) {
        return given()
                .contentType(ContentType.JSON)
                .body(userBody(id, name, surname, email))
                .when()
                .post(USERS_V1_API_PATH)
                .then()
                .statusCode(201)
                .extract()
                .jsonPath()
                .getUUID("id");
    }

    private PaymentCard createCardInDb(UUID userId, String number, String holder) {
        User user = userRepository.findById(userId).orElseThrow();
        PaymentCard card = new PaymentCard();
        card.setUser(user);
        card.setNumber(number);
        card.setHolder(holder);
        card.setExpirationDate(LocalDate.now().plusYears(3));
        card.setActive(true);
        return paymentCardRepository.save(card);
    }

    // ---------- POST /api/v1/users ----------

    @Nested
    @DisplayName("POST create")
    class Create {

        @Test
        @DisplayName("creates user and persists it to DB")
        void shouldCreateUser() {
            UUID id = given()
                    .contentType(ContentType.JSON)
                    .body(userBody("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan.petrov@example.com"))
                    .when()
                    .post(USERS_V1_API_PATH)
                    .then()
                    .statusCode(201)
                    .body("id", notNullValue())
                    .body("name", equalTo("Ivan"))
                    .body("surname", equalTo("Petrov"))
                    .body("email", equalTo("ivan.petrov@example.com"))
                    .body("birthDate", equalTo("1998-05-20"))
                    .extract()
                    .jsonPath()
                    .getUUID("id");

            User saved = userRepository.findById(id).orElseThrow();
            assertEquals("Ivan", saved.getName());
            assertEquals("Petrov", saved.getSurname());
            assertEquals("ivan.petrov@example.com", saved.getEmail());
            assertEquals(LocalDate.of(1998, 5, 20), saved.getBirthDate());
        }

        @Test
        @DisplayName("returns 400 when name is blank")
        void shouldReturn400WhenNameBlank() {
            given()
                    .contentType(ContentType.JSON)
                    .body(userBody("d25b2890-7b96-4cc1-9e64-da698f352977", "", "Petrov", "ivan@example.com"))
                    .when()
                    .post(USERS_V1_API_PATH)
                    .then()
                    .statusCode(400);

            assertEquals(0, userRepository.count());
        }

        @Test
        @DisplayName("returns 400 when email is invalid")
        void shouldReturn400WhenEmailInvalid() {
            given()
                    .contentType(ContentType.JSON)
                    .body(userBody("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "not-an-email"))
                    .when()
                    .post(USERS_V1_API_PATH)
                    .then()
                    .statusCode(400);

            assertEquals(0, userRepository.count());
        }

        @Test
        @DisplayName("returns 400 when body is empty")
        void shouldReturn400WhenBodyEmpty() {
            given()
                    .contentType(ContentType.JSON)
                    .body("{}")
                    .when()
                    .post(USERS_V1_API_PATH)
                    .then()
                    .statusCode(400);
        }
    }

    // ---------- GET /api/v1/users/{id} ----------

    @Nested
    @DisplayName("GET findById")
    class FindById {

        @Test
        @DisplayName("returns user by id")
        void shouldReturnUser() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .when()
                    .get(BY_ID, id)
                    .then()
                    .statusCode(200)
                    .body("id", equalTo(id.toString()))
                    .body("name", equalTo("Ivan"))
                    .body("surname", equalTo("Petrov"))
                    .body("email", equalTo("ivan@example.com"));
        }

        @Test
        @DisplayName("returns 404 when user does not exist")
        void shouldReturn404() {
            given()
                    .when()
                    .get(BY_ID, NOT_EXISTING_ID)
                    .then()
                    .statusCode(404);
        }
    }

    // ---------- GET /api/v1/users ----------

    @Nested
    @DisplayName("GET findAll")
    class FindAll {

        @Test
        @DisplayName("returns empty page when there are no users")
        void shouldReturnEmptyPage() {
            given()
                    .when()
                    .get(USERS_V1_API_PATH)
                    .then()
                    .statusCode(200)
                    .body("content", empty())
                    .body("totalElements", equalTo(0));
        }

        @Test
        @DisplayName("returns users sorted by surname ASC by default")
        void shouldReturnSortedBySurnameByDefault() {
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352978", "Anna", "Zaitseva", "anna@example.com");
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352979", "Boris", "Abramov", "boris@example.com");
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352976", "Vera", "Morozova", "vera@example.com");

            given()
                    .when()
                    .get(USERS_V1_API_PATH)
                    .then()
                    .statusCode(200)
                    .body("totalElements", equalTo(3))
                    .body("content.surname", contains("Abramov", "Morozova", "Zaitseva"));
        }

        @Test
        @DisplayName("supports pagination")
        void shouldPaginate() {
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352978", "Anna", "Aaa", "a@example.com");
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352979", "Boris", "Bbb", "b@example.com");
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352976", "Vera", "Ccc", "c@example.com");

            given()
                    .queryParam("page", 1)
                    .queryParam("size", 2)
                    .when()
                    .get(USERS_V1_API_PATH)
                    .then()
                    .statusCode(200)
                    .body("content", hasSize(1))
                    .body("content[0].surname", equalTo("Ccc"))
                    .body("totalElements", equalTo(3))
                    .body("totalPages", equalTo(2));
        }

        @Test
        @DisplayName("supports custom sorting")
        void shouldSortByCustomField() {
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352978", "Anna", "Aaa", "a@example.com");
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352979", "Boris", "Bbb", "b@example.com");

            given()
                    .queryParam("sort", "name,desc")
                    .when()
                    .get(USERS_V1_API_PATH)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Boris", "Anna"));
        }

        @Test
        @DisplayName("filters users by search param")
        void shouldFilterBySearch() {
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352978", "Anna", "Sidorova", "anna@example.com");

            given()
                    .queryParam("search", "Ivan")
                    .when()
                    .get(USERS_V1_API_PATH)
                    .then()
                    .statusCode(200)
                    .body("content", hasSize(1))
                    .body("content[0].name", equalTo("Ivan"));
        }

        @Test
        @DisplayName("blank search param is ignored")
        void shouldIgnoreBlankSearch() {
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");
            createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352978", "Anna", "Sidorova", "anna@example.com");

            given()
                    .queryParam("search", "   ")
                    .when()
                    .get(USERS_V1_API_PATH)
                    .then()
                    .statusCode(200)
                    .body("content", hasSize(2));
        }
    }

    // ---------- PUT /api/v1/users/{id} ----------

    @Nested
    @DisplayName("PUT update")
    class Update {

        @Test
        @DisplayName("updates user and persists changes to DB")
        void shouldUpdateUser() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            Map<String, Object> updated = userBody("d25b2890-7b96-4cc1-9e64-da698f352975", "Petr", "Ivanov", "petr.ivanov@example.com");
            updated.put("birthDate", "2000-01-15");

            given()
                    .contentType(ContentType.JSON)
                    .body(updated)
                    .when()
                    .put(BY_ID, id)
                    .then()
                    .statusCode(200)
                    .body("id", equalTo(id.toString()))
                    .body("name", equalTo("Petr"))
                    .body("surname", equalTo("Ivanov"))
                    .body("email", equalTo("petr.ivanov@example.com"))
                    .body("birthDate", equalTo("2000-01-15"));

            User fromDb = userRepository.findById(id).orElseThrow();
            assertEquals("Petr", fromDb.getName());
            assertEquals("Ivanov", fromDb.getSurname());
            assertEquals("petr.ivanov@example.com", fromDb.getEmail());
            assertEquals(LocalDate.of(2000, 1, 15), fromDb.getBirthDate());
        }

        @Test
        @DisplayName("returns 404 when user does not exist")
        void shouldReturn404() {
            given()
                    .contentType(ContentType.JSON)
                    .body(userBody("d25b2890-7b96-4cc1-9e64-da698f352977", "Petr", "Ivanov", "petr@example.com"))
                    .when()
                    .put(BY_ID, NOT_EXISTING_ID)
                    .then()
                    .statusCode(404);
        }

        @Test
        @DisplayName("returns 400 on invalid body and leaves DB unchanged")
        void shouldReturn400OnInvalidBody() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .contentType(ContentType.JSON)
                    .body(userBody("d25b2890-7b96-4cc1-9e64-da698f352977", "", "Ivanov", "bad-email"))
                    .when()
                    .put(BY_ID, id)
                    .then()
                    .statusCode(400);

            User fromDb = userRepository.findById(id).orElseThrow();
            assertEquals("Ivan", fromDb.getName());
            assertEquals("ivan@example.com", fromDb.getEmail());
        }
    }

    // ---------- DELETE /api/v1/users/{id} ----------

    @Nested
    @DisplayName("DELETE deleteById")
    class Delete {

        @Test
        @DisplayName("deletes user from DB")
        void shouldDeleteUser() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .when()
                    .delete(BY_ID, id)
                    .then()
                    .statusCode(204);

            assertFalse(userRepository.existsById(id));
        }

        @Test
        @DisplayName("cascades deletion to payment cards")
        void shouldCascadeDeleteCards() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");
            createCardInDb(id, "4111111111111111", "IVAN PETROV");
            createCardInDb(id, "5555555555554444", "IVAN PETROV");
            assertEquals(2, paymentCardRepository.count());

            given()
                    .when()
                    .delete(BY_ID, id)
                    .then()
                    .statusCode(204);

            assertFalse(userRepository.existsById(id));
            assertEquals(0, paymentCardRepository.count());
        }

        @Test
        @DisplayName("returns 404 when user does not exist")
        void shouldReturn404() {
            given()
                    .when()
                    .delete(BY_ID, NOT_EXISTING_ID)
                    .then()
                    .statusCode(404);
        }
    }

    // ---------- PATCH /api/v1/users/{id}/status ----------

    @Nested
    @DisplayName("PATCH updateActiveStatus")
    class UpdateActiveStatus {

        @Test
        @DisplayName("deactivates and activates user")
        void shouldToggleActiveStatus() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .queryParam("active", false)
                    .when()
                    .patch(STATUS, id)
                    .then()
                    .statusCode(204);
            assertFalse(userRepository.findById(id).orElseThrow().isActive());

            given()
                    .queryParam("active", true)
                    .when()
                    .patch(STATUS, id)
                    .then()
                    .statusCode(204);
            assertTrue(userRepository.findById(id).orElseThrow().isActive());
        }

        @Test
        @DisplayName("returns 404 when user does not exist")
        void shouldReturn404() {
            given()
                    .queryParam("active", true)
                    .when()
                    .patch(STATUS, NOT_EXISTING_ID)
                    .then()
                    .statusCode(404);
        }

        @Test
        @DisplayName("returns 400 when 'active' param is missing")
        void shouldReturn400WhenParamMissing() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .when()
                    .patch(STATUS, id)
                    .then()
                    .statusCode(400);
        }

        @Test
        @DisplayName("returns 400 when 'active' param is not boolean")
        void shouldReturn400WhenParamInvalid() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .queryParam("active", "maybe")
                    .when()
                    .patch(STATUS, id)
                    .then()
                    .statusCode(400);
        }
    }

    // ---------- GET /api/v1/users/{id}/payment-cards ----------

    @Nested
    @DisplayName("GET readPaymentCardsByUserId")
    class ReadPaymentCards {

        @Test
        @DisplayName("returns only cards of the requested user")
        void shouldReturnCardsOfUser() {
            UUID ivanId = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");
            UUID annaId = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352978", "Anna", "Sidorova", "anna@example.com");
            createCardInDb(ivanId, "4111111111111111", "IVAN PETROV");
            createCardInDb(ivanId, "5555555555554444", "IVAN PETROV");
            createCardInDb(annaId, "378282246310005", "ANNA SIDOROVA");

            given()
                    .when()
                    .get(CARDS, ivanId)
                    .then()
                    .statusCode(200)
                    .body("$", hasSize(2))
                    .body("holder", contains("IVAN PETROV", "IVAN PETROV"));
        }

        @Test
        @DisplayName("returns empty list when user has no cards")
        void shouldReturnEmptyList() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .when()
                    .get(CARDS, id)
                    .then()
                    .statusCode(200)
                    .body("$", empty());
        }
    }

    // ---------- GET /api/v1/users/email/{email} ----------

    @Nested
    @DisplayName("GET findByEmail")
    class FindByEmail {

        @Test
        @DisplayName("returns user by email")
        void shouldReturnUser() {
            UUID id = createUserViaApi("d25b2890-7b96-4cc1-9e64-da698f352977", "Ivan", "Petrov", "ivan@example.com");

            given()
                    .when()
                    .get(BY_EMAIL, "ivan@example.com")
                    .then()
                    .statusCode(200)
                    .body("id", equalTo(id.toString()))
                    .body("name", equalTo("Ivan"))
                    .body("surname", equalTo("Petrov"))
                    .body("email", equalTo("ivan@example.com"));
        }

        @Test
        @DisplayName("returns 404 when user does not exist")
        void shouldReturn404() {
            given()
                    .when()
                    .get(BY_EMAIL, NOT_EXISTING_EMAIL)
                    .then()
                    .statusCode(404);
        }
    }
}
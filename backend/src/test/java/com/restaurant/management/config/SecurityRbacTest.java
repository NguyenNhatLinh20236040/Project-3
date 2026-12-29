package com.restaurant.management.config;

import com.restaurant.management.entity.Order;
import com.restaurant.management.entity.OrderItem;
import com.restaurant.management.entity.OrderItemStatusHistory;
import com.restaurant.management.entity.OrderStatusHistory;
import com.restaurant.management.entity.Reservation;
import com.restaurant.management.entity.RestaurantTable;
import com.restaurant.management.repository.MenuItemRepository;
import com.restaurant.management.repository.OrderItemStatusHistoryRepository;
import com.restaurant.management.repository.OrderRepository;
import com.restaurant.management.repository.OrderStatusHistoryRepository;
import com.restaurant.management.repository.ReservationRepository;
import com.restaurant.management.repository.RestaurantTableRepository;
import com.restaurant.management.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityRbacTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private RestaurantTableRepository tableRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderStatusHistoryRepository orderHistoryRepository;

    @Autowired
    private OrderItemStatusHistoryRepository itemHistoryRepository;

    private Long reservationId;
    private Long tableId;

    @BeforeEach
    void setUp() {
        RestaurantTable table = tableRepository.findAll().stream().findFirst()
                .orElseGet(() -> tableRepository.save(RestaurantTable.builder()
                        .tableNumber("Bàn Test RBAC")
                        .capacity(4)
                        .zone("Tầng 1")
                        .status(RestaurantTable.TableStatus.AVAILABLE)
                        .build()));
        tableId = table.getId();

        Reservation reservation = reservationRepository.save(Reservation.builder()
                .customerName("Khách Test")
                .customerPhone("0901234567")
                .guestCount(2)
                .reservationTime(LocalDateTime.now().plusHours(2))
                .status(Reservation.ReservationStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build());
        reservationId = reservation.getId();
    }

    @Test
    void guestCanAccessPublicEndpointsButIsBlockedFromInternalApis() throws Exception {
        mockMvc.perform(get("/api/menu"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/tables"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reservations"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/statistics/dashboard"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "staff", authorities = "ROLE_STAFF")
    void staffCanHandleReservationsAndPosOperationsButNotAdminManagement() throws Exception {
        mockMvc.perform(get("/api/reservations"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/reservations/" + reservationId + "/status")
                        .param("status", "CONFIRMED")
                        .param("tableId", String.valueOf(tableId)))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/tables/" + tableId + "/status")
                        .param("status", "OCCUPIED"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/statistics/dashboard"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/tables")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tableNumber\":\"Bàn 99\",\"capacity\":4,\"zone\":\"VIP\",\"status\":\"AVAILABLE\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminManagesAccounts() throws Exception {
        String account = "{\"username\":\"nv_moi\",\"password\":\"mat-khau-thu\",\"fullName\":\"NV Mới\",\"role\":\"ROLE_STAFF\"}";
        Long id = userRepository.findByUsername("staff").orElseThrow().getId();
        List<Supplier<MockHttpServletRequestBuilder>> calls = List.of(
                () -> get("/api/users"),
                () -> post("/api/users").contentType(MediaType.APPLICATION_JSON).content(account),
                () -> put("/api/users/" + id).contentType(MediaType.APPLICATION_JSON).content(account),
                () -> patch("/api/users/" + id + "/active").param("active", "true"),
                () -> put("/api/users/" + id + "/password").contentType(MediaType.APPLICATION_JSON).content(account));

        for (Supplier<MockHttpServletRequestBuilder> call : calls) {
            mockMvc.perform(call.get()).andExpect(status().isUnauthorized());
            for (String denied : new String[]{"ROLE_STAFF", "ROLE_KITCHEN", "ROLE_CUSTOMER"}) {
                mockMvc.perform(call.get().with(role(denied))).andExpect(status().isForbidden());
            }
            mockMvc.perform(call.get().with(role("ROLE_ADMIN")))
                    .andExpect(status().is2xxSuccessful())
                    .andExpect(content().string(not(containsString("password"))));
        }
    }

    @Test
    void badAccountFieldsAreABadRequest() throws Exception {
        String valid = "{\"username\":\"nv_moi\",\"password\":\"mat-khau-thu\",\"fullName\":\"NV Mới\",\"role\":\"ROLE_STAFF\"}";
        for (String bad : new String[]{
                valid.replace("mat-khau-thu", "7-ky-tu"),
                valid.replace("mat-khau-thu", " ".repeat(8)),
                valid.replace("mat-khau-thu", "x".repeat(65)),
                valid.replace("nv_moi", "x".repeat(51)),
                valid.replace("NV Mới", "  "),
                valid.replace("\"ROLE_STAFF\"", "null")}) {
            mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(bad).with(role("ROLE_ADMIN")))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @WithMockUser(username = "staff", authorities = "ROLE_STAFF")
    void currentUserResponseHasNoPassword() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("staff"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void h2ConsoleOnlyAnswersThisComputer() {
        assertThat(environment.getProperty("spring.h2.console.settings.web-allow-others", Boolean.class, false)).isFalse();
    }

    @Test
    void cancellingADishNeedsStaffAndAReason() throws Exception {
        String noReason = "{\"quantity\":1,\"reason\":\"  \"}";

        mockMvc.perform(post("/api/orders/items/1/cancel").contentType(MediaType.APPLICATION_JSON).content(noReason))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/orders/items/1/cancel").contentType(MediaType.APPLICATION_JSON).content(noReason)
                        .with(user("staff").authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").exists());
    }

    @Test
    void tooLongDishNoteIsABadRequest() throws Exception {
        String order = "{\"tableId\":" + tableId + ",\"items\":[{\"menuItemId\":1,\"quantity\":1,\"note\":\"" + "x".repeat(256) + "\"}]}";

        mockMvc.perform(post("/api/orders/customer").contentType(MediaType.APPLICATION_JSON).content(order))
                .andExpect(status().isBadRequest());
    }

    @Test
    void waiterNameComesFromTheAccountNotTheRequest() throws Exception {
        String order = "{\"serverName\":\"Người khác\",\"orderType\":\"TAKEAWAY\",\"items\":[{\"menuItemId\":"
                + menuItemRepository.findAll().get(0).getId() + ",\"quantity\":1}]}";
        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(order).with(role("ROLE_STAFF")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serverName").value("nguoi-thu"));
    }

    @Test
    void everyBillActionIsRecordedUnderTheSignedInAccount() throws Exception {
        Long menuItem = menuItemRepository.findAll().get(0).getId();
        String dish = "{\"menuItemId\":" + menuItem + ",\"quantity\":1}";
        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderType\":\"TAKEAWAY\",\"items\":[" + dish + "]}").with(as("lan"))).andExpect(status().isCreated());
        Order order = orderRepository.findAllByOrderByCreatedAtDesc().get(0);
        String path = "/api/orders/" + order.getId();

        mockMvc.perform(post(path + "/items").contentType(MediaType.APPLICATION_JSON).content("[" + dish + "]").with(as("minh")))
                .andExpect(status().isOk());
        Long added = order.getItems().get(1).getId();
        mockMvc.perform(post("/api/orders/items/" + added + "/cancel").contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":1,\"reason\":\"Khách đổi ý\"}").with(as("hoa"))).andExpect(status().isOk());
        mockMvc.perform(patch(path + "/status").param("status", "PREPARING").with(as("tam"))).andExpect(status().isOk());
        mockMvc.perform(post(path + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"paymentMethod\":\"CASH\"}").with(as("thu"))).andExpect(status().isOk());

        assertThat(itemHistoryRepository.findByOrderItemIdOrderByOccurredAtAsc(added))
                .extracting(OrderItemStatusHistory::getActor).containsExactly("minh", "hoa");
        assertThat(orderHistoryRepository.findByOrderIdOrderByOccurredAtAsc(order.getId()))
                .extracting(OrderStatusHistory::getActor).containsExactly("lan", "tam", "thu");
    }

    @Test
    void adminCannotLockOrDemoteThemselfThroughTheApi() throws Exception {
        Long id = userRepository.findByUsername("admin").orElseThrow().getId();
        var admin = user("admin").authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mockMvc.perform(patch("/api/users/" + id + "/active").param("active", "false").with(admin))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/users/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Sếp\",\"role\":\"ROLE_STAFF\"}").with(admin)).andExpect(status().isBadRequest());
    }

    private static UserRequestPostProcessor as(String username) {
        return user(username).authorities(new SimpleGrantedAuthority("ROLE_STAFF"));
    }

    @Test
    void onlyStaffAndAdminMoveABill() throws Exception {
        mockMvc.perform(post("/api/orders/1/move").param("fromTableId", "1").param("tableId", "2")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/orders/1/move").param("fromTableId", "1").param("tableId", "2").with(role("ROLE_KITCHEN"))).andExpect(status().isForbidden());
        // Past the permission check: this order simply does not exist
        for (String allowed : new String[]{"ROLE_STAFF", "ROLE_ADMIN"}) {
            mockMvc.perform(post("/api/orders/999999/move").param("fromTableId", "1").param("tableId", "2").with(role(allowed))).andExpect(status().isNotFound());
        }
    }

    @Test
    void onlyAdminChangesCategories() throws Exception {
        String body = "{\"name\":\"Danh mục thử\"}";
        List<Supplier<MockHttpServletRequestBuilder>> calls = List.of(
                () -> post("/api/categories").contentType(MediaType.APPLICATION_JSON).content(body),
                () -> put("/api/categories/1").contentType(MediaType.APPLICATION_JSON).content(body),
                () -> delete("/api/categories/1"));
        for (Supplier<MockHttpServletRequestBuilder> call : calls) {
            mockMvc.perform(call.get()).andExpect(status().isUnauthorized());
            for (String denied : new String[]{"ROLE_STAFF", "ROLE_KITCHEN"}) {
                mockMvc.perform(call.get().with(role(denied))).andExpect(status().isForbidden());
            }
        }
        mockMvc.perform(calls.get(0).get().with(role("ROLE_ADMIN"))).andExpect(status().isCreated());
    }

    @Test
    void badCategoryFieldsAreABadRequest() throws Exception {
        for (String bad : new String[]{
                "{\"name\":\"" + "x".repeat(101) + "\"}",
                "{\"name\":\"  \"}",
                "{\"name\":\"Thử\",\"description\":\"" + "x".repeat(256) + "\"}"}) {
            mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON).content(bad).with(role("ROLE_ADMIN")))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void malformedCustomerOrderIsABadRequest() throws Exception {
        String longNote = "{\"tableId\":" + tableId + ",\"note\":\"" + "x".repeat(501) + "\",\"items\":[{\"menuItemId\":1,\"quantity\":1}]}";
        String noItemList = "{\"tableId\":" + tableId + ",\"items\":null}";

        for (String order : new String[]{longNote, noItemList}) {
            mockMvc.perform(post("/api/orders/customer").contentType(MediaType.APPLICATION_JSON).content(order))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @WithMockUser(username = "staff", authorities = "ROLE_STAFF")
    void tooLongNoteOnAnAddedDishIsABadRequest() throws Exception {
        Long openOrder = orderRepository.save(Order.builder().orderNumber("ORD-RBAC").build()).getId();

        mockMvc.perform(post("/api/orders/" + openOrder + "/items").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"menuItemId\":1,\"quantity\":1,\"note\":\"" + "x".repeat(256) + "\"}]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin", authorities = "ROLE_ADMIN")
    void adminCanAccessAllOperationsAndManagementEndpoints() throws Exception {
        mockMvc.perform(get("/api/reservations"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/statistics/dashboard"))
                .andExpect(status().isOk());
    }

    @Test
    void kitchenCooksAndServesButNeverTouchesOrdersOrPayments() throws Exception {
        Long dish = waitingDish();
        for (String step : new String[]{"COOKING", "READY", "SERVED"}) {
            mockMvc.perform(patch("/api/orders/items/" + dish + "/status").param("status", step).with(role("ROLE_KITCHEN")))
                    .andExpect(status().isOk());
        }

        String order = "{\"tableId\":" + tableId + ",\"items\":[{\"menuItemId\":1,\"quantity\":1}]}";
        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(order).with(role("ROLE_KITCHEN")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/orders/1/checkout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"CASH\"}").with(role("ROLE_KITCHEN")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/orders/items/1/cancel").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1,\"reason\":\"x\"}").with(role("ROLE_KITCHEN")))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/orders/1/status").param("status", "SERVED").with(role("ROLE_KITCHEN")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reservations").with(role("ROLE_KITCHEN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyKitchenOrAdminSendsADishBackToTheQueue() throws Exception {
        Long dish = waitingDish();
        for (String allowed : new String[]{"ROLE_KITCHEN", "ROLE_ADMIN"}) {
            mockMvc.perform(patch("/api/orders/items/" + dish + "/status").param("status", "COOKING").with(role("ROLE_STAFF")))
                    .andExpect(status().isOk());
            mockMvc.perform(patch("/api/orders/items/" + dish + "/status").param("status", "QUEUED").with(role("ROLE_STAFF")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").exists());
            mockMvc.perform(patch("/api/orders/items/" + dish + "/status").param("status", "QUEUED").with(role(allowed)))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void pressFromAnOutdatedScreenIsRejected() throws Exception {
        Long dish = waitingDish();
        for (String step : new String[]{"COOKING", "READY"}) {
            mockMvc.perform(patch("/api/orders/items/" + dish + "/status").param("status", step).with(role("ROLE_KITCHEN")))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(patch("/api/orders/items/" + dish + "/status").param("status", "COOKING").param("from", "QUEUED")
                        .with(role("ROLE_KITCHEN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void kitchenScreenIsForInternalRolesOnly() throws Exception {
        mockMvc.perform(get("/api/kitchen/items")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/kitchen/items").with(role("ROLE_CUSTOMER"))).andExpect(status().isForbidden());
        for (String allowed : new String[]{"ROLE_KITCHEN", "ROLE_STAFF", "ROLE_ADMIN"}) {
            mockMvc.perform(get("/api/kitchen/items").with(role(allowed))).andExpect(status().isOk());
        }

        Long menuItem = menuItemRepository.findAll().get(0).getId();
        mockMvc.perform(patch("/api/kitchen/menu-items/" + menuItem + "/availability").param("available", "false")
                        .with(role("ROLE_KITCHEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isAvailable").value(false));
    }

    private static UserRequestPostProcessor role(String role) {
        return user("nguoi-thu").authorities(new SimpleGrantedAuthority(role));
    }

    private Long waitingDish() {
        Order order = Order.builder().orderNumber("ORD-BEP").build();
        order.addItem(OrderItem.builder().menuItem(menuItemRepository.findAll().get(0)).price(BigDecimal.TEN).build());
        return orderRepository.save(order).getItems().get(0).getId();
    }
}

package com.restaurant.management.config;

import com.restaurant.management.entity.Order;
import com.restaurant.management.entity.Reservation;
import com.restaurant.management.entity.RestaurantTable;
import com.restaurant.management.repository.OrderRepository;
import com.restaurant.management.repository.ReservationRepository;
import com.restaurant.management.repository.RestaurantTableRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
    void onlyAdminCanCreateAccounts() throws Exception {
        String account = "{\"username\":\"nv_moi\",\"password\":\"mat-khau-thu\",\"fullName\":\"NV Mới\",\"role\":\"ROLE_STAFF\"}";

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(account))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(account)
                        .with(user("staff").authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(account)
                        .with(user("admin").authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ROLE_STAFF"));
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
    void malformedCustomerOrderIsABadRequest() throws Exception {
        String longServerName = "{\"tableId\":" + tableId + ",\"serverName\":\"" + "x".repeat(51) + "\",\"items\":[{\"menuItemId\":1,\"quantity\":1}]}";
        String noItemList = "{\"tableId\":" + tableId + ",\"items\":null}";

        for (String order : new String[]{longServerName, noItemList}) {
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
}


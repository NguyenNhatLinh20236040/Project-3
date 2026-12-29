package com.restaurant.management.controller;

import com.restaurant.management.dto.KitchenItemDto;
import com.restaurant.management.dto.MenuItemDto;
import com.restaurant.management.service.KitchenService;
import com.restaurant.management.service.MenuItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/kitchen")
@RequiredArgsConstructor
@Tag(name = "Kitchen Display", description = "Màn hình bếp: món chờ nấu, đang nấu, chờ bưng")
public class KitchenController {

    private final KitchenService kitchenService;
    private final MenuItemService menuItemService;

    @GetMapping("/items")
    @Operation(summary = "Các món bếp cần xử lý, chờ lâu nhất trước")
    public ResponseEntity<List<KitchenItemDto>> getItems() {
        return ResponseEntity.ok(kitchenService.getItems());
    }

    @PatchMapping("/menu-items/{menuItemId}/availability")
    @Operation(summary = "Bếp báo hết món hoặc mở bán lại")
    public ResponseEntity<MenuItemDto> setAvailability(@PathVariable Long menuItemId, @RequestParam boolean available) {
        return ResponseEntity.ok(menuItemService.setAvailability(menuItemId, available));
    }
}

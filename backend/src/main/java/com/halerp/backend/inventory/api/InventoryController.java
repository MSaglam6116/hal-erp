package com.halerp.backend.inventory.api;

import com.halerp.backend.inventory.api.dto.BranchInventoryResponse;
import com.halerp.backend.inventory.api.dto.LotInventoryResponse;
import com.halerp.backend.inventory.application.InventoryQueryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class InventoryController {
    private final InventoryQueryService inventoryQueryService;
    public InventoryController(InventoryQueryService inventoryQueryService) {
        this.inventoryQueryService = inventoryQueryService;
    }
    @GetMapping("/branches/{branchId}/inventory")
    public List<BranchInventoryResponse> getBranchInventory(@PathVariable UUID branchId) {
        return inventoryQueryService.getBranchInventory(branchId);
    }
    @GetMapping("/lots/{lotId}/inventory")
    public LotInventoryResponse getLotInventory(@PathVariable UUID lotId) {
        return inventoryQueryService.getLotInventory(lotId);
    }
}

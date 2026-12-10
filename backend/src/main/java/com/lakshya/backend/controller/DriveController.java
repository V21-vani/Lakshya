package com.lakshya.backend.controller;

import com.lakshya.backend.model.PlacementDrive;
import com.lakshya.backend.repository.PlacementDriveRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/drives")
public class DriveController {

    private final PlacementDriveRepository placementDriveRepository;

    public DriveController(PlacementDriveRepository placementDriveRepository) {
        this.placementDriveRepository = placementDriveRepository;
    }

    @Operation(summary = "List active placement drives", description = "Newest first")
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping
    public ResponseEntity<List<PlacementDrive>> listActive() {
        return ResponseEntity.ok(placementDriveRepository.findAllActiveOrderByCreatedDesc());
    }
}

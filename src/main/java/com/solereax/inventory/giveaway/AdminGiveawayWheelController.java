package com.solereax.inventory.giveaway;

import com.solereax.inventory.settings.AdminProofRevokeRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/settings/gaming/giveaway-wheel")
public class AdminGiveawayWheelController {
    private final GiveawayWheelService giveawayWheelService;

    public AdminGiveawayWheelController(GiveawayWheelService giveawayWheelService) {
        this.giveawayWheelService = giveawayWheelService;
    }

    @GetMapping("/entries")
    public ResponseEntity<List<GiveawayWheelAdminEntryResponse>> listEntries() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(giveawayWheelService.listAdminEntries());
    }

    @PatchMapping("/entries/{entryId}/dummy")
    public ResponseEntity<Void> setDummyStatus(@PathVariable Long entryId, @RequestParam(name = "value") boolean value) {
        giveawayWheelService.setDummyStatus(entryId, value);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/entries/{entryId}/prize")
    public ResponseEntity<Void> setPrizeValue(@PathVariable Long entryId, @RequestParam(name = "value", required = false) String value) {
        giveawayWheelService.setPrizeValue(entryId, value);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/draw")
    public ResponseEntity<GiveawayWheelDrawResponse> drawWinner(@RequestBody(required = false) GiveawayWheelDrawRequest request) {
        boolean removeWinnerFromWheel = request != null && request.removeWinnerFromWheel();
        String prizeValue = request == null ? null : request.prizeValue();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(giveawayWheelService.drawWinner(removeWinnerFromWheel, prizeValue));
    }

    @PatchMapping("/entries/{entryId}/winner/decision")
    public ResponseEntity<Void> decideWinner(@PathVariable Long entryId, @RequestParam(name = "remove") boolean remove) {
        giveawayWheelService.decideWinner(entryId, remove);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/shuffle")
    public ResponseEntity<GiveawayWheelShuffleResponse> shuffleWheel() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(giveawayWheelService.shuffleWheel());
    }

    @DeleteMapping("/entries")
    public ResponseEntity<GiveawayWheelCleanupResponse> clearEntries() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(giveawayWheelService.clearAllEntries());
    }

    @DeleteMapping("/entries/{entryId}")
    public ResponseEntity<Void> deleteEntry(@PathVariable Long entryId) {
        giveawayWheelService.deleteEntry(entryId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/entries/{entryId}/approve")
    public ResponseEntity<GiveawayWheelEntryResponse> approveEntry(@PathVariable Long entryId) {
        return ResponseEntity.ok(giveawayWheelService.approveEntry(entryId));
    }

    @PatchMapping("/entries/{entryId}/proofs/{proofType}/validate")
    public ResponseEntity<GiveawayWheelEntryResponse> validateProof(
            @PathVariable Long entryId,
            @PathVariable String proofType
    ) {
        return ResponseEntity.ok(giveawayWheelService.validateProof(entryId, proofType));
    }

    @PatchMapping("/entries/{entryId}/reject")
    public ResponseEntity<GiveawayWheelEntryResponse> rejectEntry(
            @PathVariable Long entryId,
            @Valid @RequestBody AdminProofRevokeRequest request
    ) {
        return ResponseEntity.ok(giveawayWheelService.rejectEntry(entryId, request.message()));
    }

    @PatchMapping("/entries/{entryId}/proofs/{proofType}/revoke")
    public ResponseEntity<GiveawayWheelEntryResponse> revokeProof(
            @PathVariable Long entryId,
            @PathVariable String proofType,
            @Valid @RequestBody AdminProofRevokeRequest request
    ) {
        return ResponseEntity.ok(giveawayWheelService.revokeProof(entryId, proofType, request.message()));
    }

    @PatchMapping("/entries/{entryId}/winner/reset")
    public ResponseEntity<GiveawayWheelResetResponse> resetWinnerStatus(@PathVariable Long entryId) {
        return ResponseEntity.ok(giveawayWheelService.resetWinnerStatus(entryId));
    }
}


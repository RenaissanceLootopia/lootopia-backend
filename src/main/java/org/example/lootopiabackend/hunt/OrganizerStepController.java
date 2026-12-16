package org.example.lootopiabackend.hunt;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.example.lootopiabackend.common.security.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Étapes d'une chasse de l'Organisateur connecté. Le rôle ORGANISATEUR est exigé par SecurityConfig (RG-04). */
@Tag(name = "Étapes d'une chasse")
@RestController
@RequestMapping("/api/organizer/hunts/{huntId}/steps")
public class OrganizerStepController {

    private final HuntStepService stepService;

    public OrganizerStepController(HuntStepService stepService) {
        this.stepService = stepService;
    }

    @Operation(summary = "Ajouter une étape en dernière position",
            description = "En brouillon, seul le titre est obligatoire. 20 étapes au plus par chasse.")
    @ApiResponse(responseCode = "201", description = "Étape ajoutée")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur ou la chasse est à un autre")
    @ApiResponse(responseCode = "404", description = "Chasse inexistante")
    @ApiResponse(responseCode = "409", description = "La chasse n'est plus en brouillon")
    @PostMapping
    public ResponseEntity<OrganizerStepResponse> add(@PathVariable UUID huntId,
            @Valid @RequestBody StepRequest request) {
        OrganizerStepResponse step = stepService.add(CurrentUser.idOrNull(), huntId, request);
        return ResponseEntity.created(URI.create("/api/organizer/hunts/" + huntId + "/steps/" + step.id()))
                .body(step);
    }

    @Operation(summary = "Modifier une étape", description = "Corps complet : un champ facultatif absent est effacé.")
    @ApiResponse(responseCode = "200", description = "Étape modifiée")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur ou la chasse est à un autre")
    @ApiResponse(responseCode = "404", description = "Chasse inexistante, ou étape absente de cette chasse")
    @ApiResponse(responseCode = "409", description = "La chasse n'est plus en brouillon")
    @PutMapping("/{stepId}")
    public OrganizerStepResponse update(@PathVariable UUID huntId, @PathVariable UUID stepId,
            @Valid @RequestBody StepRequest request) {
        return stepService.update(CurrentUser.idOrNull(), huntId, stepId, request);
    }

    @Operation(summary = "Supprimer une étape", description = "Les étapes suivantes remontent d'une position.")
    @ApiResponse(responseCode = "204", description = "Étape supprimée")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur ou la chasse est à un autre")
    @ApiResponse(responseCode = "404", description = "Chasse inexistante, ou étape absente de cette chasse")
    @ApiResponse(responseCode = "409", description = "La chasse n'est plus en brouillon")
    @DeleteMapping("/{stepId}")
    public ResponseEntity<Void> delete(@PathVariable UUID huntId, @PathVariable UUID stepId) {
        stepService.delete(CurrentUser.idOrNull(), huntId, stepId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Réordonner les étapes",
            description = "Tous les identifiants d'étapes de la chasse, chacun une fois, dans le nouvel ordre.")
    @ApiResponse(responseCode = "200", description = "Étapes dans le nouvel ordre")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur ou la chasse est à un autre")
    @ApiResponse(responseCode = "404", description = "Chasse inexistante")
    @ApiResponse(responseCode = "409", description = "La chasse n'est plus en brouillon")
    @PutMapping("/order")
    public List<OrganizerStepResponse> reorder(@PathVariable UUID huntId,
            @Valid @RequestBody StepOrderRequest request) {
        return stepService.reorder(CurrentUser.idOrNull(), huntId, request);
    }
}

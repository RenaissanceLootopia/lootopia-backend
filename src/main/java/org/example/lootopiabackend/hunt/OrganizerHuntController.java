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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Chasses de l'Organisateur connecté. Le rôle ORGANISATEUR est exigé par SecurityConfig (RG-04). */
@Tag(name = "Chasses de l'Organisateur")
@RestController
@RequestMapping("/api/organizer/hunts")
public class OrganizerHuntController {

    private final HuntService huntService;

    public OrganizerHuntController(HuntService huntService) {
        this.huntService = huntService;
    }

    @Operation(summary = "Lister ses chasses avec leur statut",
            description = "Uniquement les chasses de l'Organisateur connecté, les plus récemment modifiées d'abord.")
    @ApiResponse(responseCode = "200", description = "Liste des chasses, éventuellement vide")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur")
    @GetMapping
    public List<OrganizerHuntSummary> list() {
        return huntService.list(CurrentUser.idOrNull());
    }

    @Operation(summary = "Créer une chasse en brouillon")
    @ApiResponse(responseCode = "201", description = "Chasse créée en brouillon")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur")
    @PostMapping
    public ResponseEntity<OrganizerHuntResponse> create(@Valid @RequestBody HuntRequest request) {
        OrganizerHuntResponse hunt = huntService.create(CurrentUser.idOrNull(), request);
        return ResponseEntity.created(URI.create("/api/organizer/hunts/" + hunt.id())).body(hunt);
    }

    @Operation(summary = "Lire une de ses chasses, avec ses étapes et ce qu'il manque pour la publier")
    @ApiResponse(responseCode = "200", description = "Chasse détaillée")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur ou la chasse est à un autre")
    @ApiResponse(responseCode = "404", description = "Chasse inexistante")
    @GetMapping("/{huntId}")
    public OrganizerHuntResponse get(@PathVariable UUID huntId) {
        return huntService.get(CurrentUser.idOrNull(), huntId);
    }

    @Operation(summary = "Modifier les informations d'une de ses chasses",
            description = "Corps complet : un champ facultatif absent est effacé.")
    @ApiResponse(responseCode = "200", description = "Chasse modifiée")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur ou la chasse est à un autre")
    @ApiResponse(responseCode = "404", description = "Chasse inexistante")
    @ApiResponse(responseCode = "409",
            description = "Badge modifié ou description vidée sur une chasse publiée, ou chasse clôturée")
    @PutMapping("/{huntId}")
    public OrganizerHuntResponse update(@PathVariable UUID huntId, @Valid @RequestBody HuntRequest request) {
        return huntService.update(CurrentUser.idOrNull(), huntId, request);
    }

    @Operation(summary = "Publier une de ses chasses",
            description = "La chasse doit être en brouillon et complète (RG-05). Un refus pour chasse incomplète "
                    + "porte la propriété missing, au même format que la lecture d'une chasse.")
    @ApiResponse(responseCode = "200", description = "Chasse publiée")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Organisateur ou la chasse est à un autre")
    @ApiResponse(responseCode = "404", description = "Chasse inexistante")
    @ApiResponse(responseCode = "409", description = "Chasse incomplète, déjà publiée ou clôturée")
    @PostMapping("/{huntId}/publish")
    public OrganizerHuntResponse publish(@PathVariable UUID huntId) {
        return huntService.publish(CurrentUser.idOrNull(), huntId);
    }
}

package org.example.lootopiabackend.hunt;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Chasses vues par le Joueur connecté. Le rôle JOUEUR est exigé par SecurityConfig. */
@Tag(name = "Catalogue du Joueur")
@RestController
@RequestMapping("/api/hunts")
public class PlayerHuntController {

    private final CatalogService catalogService;

    public PlayerHuntController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @Operation(summary = "Lister les chasses publiées",
            description = "Uniquement les chasses publiées, les plus récemment publiées d'abord. "
                    + "Ni description, ni badge, ni étapes.")
    @ApiResponse(responseCode = "200", description = "Liste des chasses, éventuellement vide")
    @ApiResponse(responseCode = "403", description = "Le compte n'est pas Joueur")
    @GetMapping
    public List<CatalogHuntResponse> list() {
        return catalogService.list();
    }
}
